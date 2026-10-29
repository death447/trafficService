# 操作日志（审计日志）设计

日期：2026-10-29
状态：已确认（用户批准）

## 背景

系统当前没有任何操作留痕：`backend/.../annotation`、`backend/.../interceptor` 两个包为空，也没有 AOP 切面或审计表。发生「谁把工单改了、谁把车放出来了、谁动了用户权限」这类问题时无法追溯，只能翻后端 stdout 日志，而 stdout 既没有操作人，也不持久。

本设计为系统补上一套**操作日志**：一张表同时支持「按人查做过什么」和「按工单查经历过什么」，PC 后台以独立菜单查看。

## 目标

1. 所有写操作（POST/PUT/DELETE/PATCH）都留下一条记录，包含操作人、时间、模块、操作、入参、完整响应体、结果、耗时、IP。
2. 一条记录能关联到业务对象（至少工单号 `RO2026...`），支持按工单号检索。
3. 日志采集对业务零影响：记录失败不得让接口失败。
4. 敏感字段（密码、token、secret）不得落库。
5. PC 后台「系统管理 → 操作日志」可按模块、操作人、工单号、结果、时间范围筛选并查看详情。

## 非目标

- 不做日志删除/清理/归档（用户选择永久保留、只读）。
- 不做实时流式日志或 ELK 对接。
- 不记录读操作（GET），不记录被 `@PreAuthorize` 拦在控制器之外的越权请求。
- 不做移动端日志查看入口。
- 不改动现有业务表结构与业务逻辑。

## 关键决策

| 决策点 | 结论 | 理由 |
|---|---|---|
| 采集机制 | 注解 + AOP（`@OperationLog` + `@Around`） | 语义清晰（模块/操作/业务类型），可精确控制敏感字段；比拦截器全量方案可读性高得多 |
| 记录深度 | 入参 + 完整响应体 | 用户明确要求能回看「返回了什么」 |
| 写入方式 | 同步插入 + try/catch 隔离 | 内部系统写操作低频；同步保证日志不丢；异常吞掉不影响业务 |
| 保留策略 | 永久保留、只读 | 用户选择；不引入 `@EnableScheduling` |
| 查看入口 | PC 独立菜单 | 用户选择；工单号作为筛选项 |

## 数据模型

新表 `sys_oper_log`（无外键，操作人信息为快照，用户删除后日志仍完整）：

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | BIGINT PK AI | |
| `module` | VARCHAR(50) NOT NULL | 模块名，如「派单管理」 |
| `action` | VARCHAR(50) NOT NULL | 操作名，如「派单」 |
| `biz_type` | VARCHAR(50) NULL | 业务类型，如 `dispatch_order` |
| `biz_id` | BIGINT NULL | 业务主键，如工单 id |
| `biz_no` | VARCHAR(64) NULL | 业务单号，如 `RO202610280002` |
| `operator_id` | BIGINT NULL | 操作人 id（登录接口为空） |
| `operator_name` | VARCHAR(50) NULL | 操作人账号快照 |
| `operator_real_name` | VARCHAR(50) NULL | 操作人姓名快照 |
| `operator_type` | VARCHAR(20) NULL | `PC` / `MOBILE`（按请求路径判定） |
| `request_method` | VARCHAR(10) NULL | HTTP 方法 |
| `request_url` | VARCHAR(300) NULL | 请求 URI（不含 query string） |
| `class_method` | VARCHAR(200) NULL | `Controller#method` |
| `request_params` | TEXT NULL | 入参 JSON（脱敏 + 截断） |
| `response_body` | MEDIUMTEXT NULL | 响应体 JSON（脱敏 + 截断） |
| `status` | TINYINT NOT NULL | 1 成功 / 0 失败 |
| `error_msg` | VARCHAR(1000) NULL | 失败原因 |
| `cost_ms` | INT NULL | 耗时毫秒 |
| `client_ip` | VARCHAR(64) NULL | 客户端 IP |
| `user_agent` | VARCHAR(500) NULL | UA |
| `create_time` | DATETIME DEFAULT CURRENT_TIMESTAMP | |

索引：`idx_log_create_time(create_time)`、`idx_log_operator(operator_id)`、`idx_log_biz_no(biz_no)`、`idx_log_module(module)`。

## 采集链路

### 注解

```java
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperationLog {
    String module();                  // 模块名
    String action();                  // 操作名
    String bizType() default "";      // 业务类型
    String bizNo() default "";        // SpEL，取业务单号/主键
    String operatorName() default ""; // SpEL，无登录态时（登录接口）取操作人
}
```

示例：`@OperationLog(module = "派单管理", action = "派单", bizType = "dispatch_order", bizNo = "#id")`。

### 切面执行顺序

`@Around("@annotation(operationLog)")`：

1. **进入前**读取请求上下文：`HttpServletRequest`（`RequestContextHolder`）、登录态（`SecurityContextHolder` → `CustomUserDetails`）、IP、UA、`operator_type`。必须先取登录态，因为登出类接口执行后上下文会被清空。
2. 执行 `proceed()`，用 `System.nanoTime()` 计时。
3. 结果判定：`Result.code == 200` → 成功；否则失败，`error_msg` 取 `Result.message`。抛出未捕获异常时记失败、`error_msg` 取异常消息，然后**原样 rethrow**（异常处理仍交给 `GlobalExceptionHandler`）。
4. 序列化入参与响应体（规则见下）。
5. 解析 `biz_no`（规则见下）。
6. 组装实体并同步 `INSERT`，整段包在 `try/catch`，异常只 `log.warn`。
7. 返回业务结果。

### 脱敏规则

- 入参按键值对序列化，字段名匹配 `(?i)password|passwd|pwd|token|secret|credential` 的值一律替换为 `***`（递归处理嵌套对象与数组）。登录请求的 `password`、登录响应里的 `token` 都会被遮蔽。
- 跳过并特殊处理：`MultipartFile`（只记 `{"fileName":..., "size":...}`）、`HttpServletRequest`/`HttpServletResponse`、`BindingResult`、`byte[]`。
- 无法序列化的对象记 `"[unserializable]"`，不抛异常。

### 截断

- `request_params` 超过 8000 字符截断并追加 `...(truncated)`。
- `response_body` 超过 20000 字符截断并追加 `...(truncated)`。

### 工单号解析

`bizType = "dispatch_order"` 时：

1. 若返回值 `Result.data` 是 `DispatchOrder`（创建/派单/完成/中止等），直接用其 `orderNo` 与 `id`；
2. 否则若 SpEL 结果可解析为数字 id，按 id 查 `dispatch_order.order_no`；
3. 都没有则 `biz_no` 留空、`biz_id` 仍记录。

这样「工单号」筛选框支持直接输入 `RO202610280002`，同时保留 id 便于精确关联。

## 查询 API

`/api/operation-logs`，全部 `@PreAuthorize("hasAuthority('log:query')")`：

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/operation-logs` | 分页列表，参数 `module`、`action`、`operator`（账号或姓名模糊）、`bizNo`（模糊）、`status`、`from`、`to`（`yyyy-MM-dd HH:mm:ss`）、`page`、`size`；返回 `PageParams` 结构，列表不返回大字段 |
| GET | `/api/operation-logs/{id}` | 详情，含 `request_params` / `response_body` / `error_msg` |
| GET | `/api/operation-logs/options` | `{ modules: [...], actions: [...] }`，供筛选下拉 |

列表 SQL 只查摘要字段（不含 `request_params`、`response_body`），避免翻页时把大字段拉进内存。

## 权限与菜单

沿用现有 MODULE + BUTTON 模型：

- `id=78`「操作日志」`log:manage` MODULE，`parent_id=0`，`sort_order=16`
- `id=79`「日志查询」`log:query` BUTTON，`parent_id=78`，`sort_order=1`
- 授予 `role_code='ADMIN'`（`INSERT ... SELECT ... WHERE NOT EXISTS` 写法，可重复执行）

## 前端

- `frontend/src/api/operationLog.js`：`listLogs` / `getLog` / `getLogOptions`
- `frontend/src/views/log/OperationLogList.vue`：
  - 筛选区：模块下拉（来自 options）、操作关键字、工单号、操作人、结果、起止日期
  - 列表：时间 / 模块 / 操作 / 工单号 / 操作人 / 结果 / 耗时 / IP / 详情
  - 详情弹窗：基本信息 + 「入参」「响应」「错误」三段等宽文本块
  - 复用 `PaginationBar`、`.panel/.data-table/.modal` 现有样式
- 路由 `/operation-logs`，`meta.permissions: ['log:manage']`
- `App.vue` 侧栏新增「操作日志」（`v-auth="'log:manage'"`），并加页面标题映射

## 覆盖清单

| 模块 | 接口 |
|---|---|
| 认证 | 登录、登出、修改个人资料 |
| 派单管理 | 创建、编辑、派单、完成、中止、改派事故车、释放认领、标记自离 |
| 救援执行 | 修改资料、绑定车辆、位置上报、接单、拒单、签到、现场信息、停车信息、入库登记、媒体上传/删除、完成任务、认领/释放/已处理/自离事故车 |
| 扣留车辆 | 入库、编辑、出库、清理、媒体上传/删除 |
| 施救车辆 | 新增、编辑、删除 |
| 车型管理 | 新增、编辑 |
| 片区管理 | 新增、编辑、删除 |
| 停车场管理 | 新增、编辑、删除、车位新增/编辑/删除 |
| 排班管理 | 新增、编辑、删除 |
| 字典管理 | 新增、编辑、删除 |
| 用户管理 | 新增、编辑、删除、分配角色 |
| 角色管理 | 新增、编辑、删除、分配权限、单条加/减权限 |
| 权限管理 | 新增、编辑、删除、递归删除 |
| 事故处理 | 事故评价 |

## 错误处理与边界

- 日志写入失败：`log.warn` 后继续返回业务结果，绝不改变业务响应。
- 业务失败：`status=0` + `error_msg`，`response_body` 仍记录（含错误 Result）。
- 登录失败：无登录态，`operator_name` 取自 `#request.username`，`status=0`。
- 并发：无共享可变状态；每个请求独立构造实体。
- 大对象：截断兜底；文件不入库。
- 权限被拒（403）发生在控制器之前，不记录。

## 测试策略

- `OperationLogAspectTest`（Mockito + `MockHttpServletRequest`）：成功路径字段齐全、失败路径状态与错误信息、密码/token 脱敏、超长截断、`MultipartFile` 特殊处理、无登录态兜底、写入异常不影响返回值、`dispatch_order` 工单号从响应体/按 id 回查。
- `OperationLogServiceTest`：筛选条件透传、分页归一、详情不存在时抛错。
- `OperationLogControllerTest`：`@WebMvcTest` 验证参数绑定与返回结构。
- 前端 `npm run build` 通过。
- 真实冒烟：启动后端，调用一次写接口，再查 `sys_oper_log` 与日志页。

## 风险与权衡

- **同步写入增加一次 INSERT**：内部系统写操作低频，可接受；后续若需异步，切面已把实体构造与写库解耦，替换为 `@Async` 即可。
- **注解漏标**：以「全部写接口逐一标注」消除；新增控制器时需遵守约定（写入 AGENTS/README 说明）。
- **响应体含敏感数据**：已用字段名脱敏兜底，但业务方新增敏感字段名（如 `idCard`）需扩展白名单正则。
- **日志表增长**：只读永久保留，长期需要归档时再单独设计。
