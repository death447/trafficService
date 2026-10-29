# 操作日志 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 为系统补上可检索的操作日志：注解 + AOP 采集所有写接口，PC 后台独立菜单可筛选查看调阅。

**Architecture:** 控制器方法标注 `@OperationLog`，`OperationLogAspect` 在 `@Around` 中采集操作人/请求/IP/耗时/入参/响应，脱敏截断后同步写入新表 `sys_oper_log`（写入异常隔离）。查询走 `OperationLogController` → `OperationLogService` → `SysOperLogMapper`，前端新增 `/operation-logs` 页面。工单相关日志通过 `biz_no` 关联 `dispatch_order.order_no`。

**Tech Stack:** Spring Boot 3.2 / Java 17 / MyBatis 注解 Mapper / MySQL 8.4 / Spring Security（`@PreAuthorize`）/ Vue 3 + Vite（自定义 CSS，无 UI 框架）/ JUnit 5 + Mockito + MockMvc。

## Global Constraints

- 数据库：`vue_springboot_system`，字符集 `utf8mb4`；迁移脚本放 `database/`，命名 `migrate_YYYY-MM-DD_<主题>.sql`，必须可重复执行（`SET @c = ... IF(@c=0, DDL, 'SELECT 1')` 模式）。
- 权限：MODULE 权限控制菜单可见，BUTTON 权限控制接口；权限 id 接着现有最大值 77 往后排。
- 后端响应统一 `com.example.backend.common.Result`；分页统一 `PageParams.normalize(page, size)` + `pp.toResult(list, total)`。
- 实体用 Lombok `@Data`，字段驼峰，MyBatis `map-underscore-to-camel-case: true`。
- 前端不使用 Element Plus，保持 `.panel` / `.data-table` / `.modal` 现有写法；按钮权限用 `v-auth` 指令。
- 日志写入失败不得影响业务响应；密码类字段不得明文落库。
- 代码注释与界面文案统一中文。

---

## File Structure

**新增（后端）**
- `backend/src/main/java/com/example/backend/annotation/OperationLog.java` — 注解定义
- `backend/src/main/java/com/example/backend/aspect/OperationLogAspect.java` — 采集切面
- `backend/src/main/java/com/example/backend/aspect/LogPayloadSanitizer.java` — 脱敏/截断/序列化工具（把切面里的纯函数拆出来，便于单测）
- `backend/src/main/java/com/example/backend/entity/SysOperLog.java` — 实体
- `backend/src/main/java/com/example/backend/entity/OperLogSummary.java` — 列表摘要视图（不含大字段）
- `backend/src/main/java/com/example/backend/mapper/SysOperLogMapper.java` — 注解 Mapper
- `backend/src/main/java/com/example/backend/service/OperationLogService.java` — 查询服务
- `backend/src/main/java/com/example/backend/controller/OperationLogController.java` — 查询接口

**新增（数据库）**
- `database/migrate_2026-10-29_operation_log.sql` — 建表 + 权限 + 授权

**新增（前端）**
- `frontend/src/api/operationLog.js`
- `frontend/src/views/log/OperationLogList.vue`

**修改**
- `database/init.sql` — 追加 `sys_oper_log` 建表与 78/79 权限（保持全新部署一致）
- `frontend/src/router/index.js` — 新增 `/operation-logs`
- `frontend/src/App.vue` — 侧栏入口 + 标题映射
- 12 个控制器加注解：`AuthController`、`DispatchController`、`RescuerMobileController`、`DetainedVehicleController`、`VehicleController`、`VehicleTypeController`、`DistrictController`、`ParkingLotController`、`ScheduleController`、`SysDictController`、`UserController`、`RoleController`、`PermissionController`、`PoliceMobileController`

**新增（测试）**
- `backend/src/test/java/com/example/backend/aspect/LogPayloadSanitizerTest.java`
- `backend/src/test/java/com/example/backend/aspect/OperationLogAspectTest.java`
- `backend/src/test/java/com/example/backend/service/OperationLogServiceTest.java`
- `backend/src/test/java/com/example/backend/controller/OperationLogControllerTest.java`

---

### Task 1: 数据库表与权限

**Files:**
- Create: `database/migrate_2026-10-29_operation_log.sql`
- Modify: `database/init.sql`（末尾追加）

**Interfaces:**
- Produces: 表 `sys_oper_log`；权限 `log:manage`(78)、`log:query`(79)，已授予 ADMIN。

- [ ] **Step 1: 写迁移脚本**

```sql
-- 操作日志（2026-10-29）
USE vue_springboot_system;

CREATE TABLE IF NOT EXISTS `sys_oper_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `module` VARCHAR(50) NOT NULL COMMENT '模块名',
  `action` VARCHAR(50) NOT NULL COMMENT '操作名',
  `biz_type` VARCHAR(50) DEFAULT NULL COMMENT '业务类型',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务主键',
  `biz_no` VARCHAR(64) DEFAULT NULL COMMENT '业务单号',
  `operator_id` BIGINT DEFAULT NULL,
  `operator_name` VARCHAR(50) DEFAULT NULL,
  `operator_real_name` VARCHAR(50) DEFAULT NULL,
  `operator_type` VARCHAR(20) DEFAULT NULL COMMENT 'PC/MOBILE',
  `request_method` VARCHAR(10) DEFAULT NULL,
  `request_url` VARCHAR(300) DEFAULT NULL,
  `class_method` VARCHAR(200) DEFAULT NULL,
  `request_params` TEXT,
  `response_body` MEDIUMTEXT,
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1成功 0失败',
  `error_msg` VARCHAR(1000) DEFAULT NULL,
  `cost_ms` INT DEFAULT NULL,
  `client_ip` VARCHAR(64) DEFAULT NULL,
  `user_agent` VARCHAR(500) DEFAULT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_log_create_time` (`create_time`),
  KEY `idx_log_operator` (`operator_id`),
  KEY `idx_log_biz_no` (`biz_no`),
  KEY `idx_log_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志';

INSERT IGNORE INTO `permission` (`id`, `permission_name`, `permission_code`, `permission_type`, `parent_id`, `sort_order`)
VALUES (78, '操作日志', 'log:manage', 'MODULE', 0, 16),
       (79, '日志查询', 'log:query', 'BUTTON', 78, 1);

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id FROM `role` r JOIN `permission` p ON p.permission_code IN ('log:manage','log:query')
 WHERE r.role_code = 'ADMIN'
   AND NOT EXISTS (SELECT 1 FROM `role_permission` rp WHERE rp.role_id = r.id AND rp.permission_id = p.id);
```

- [ ] **Step 2: 执行迁移并校验**

Run:
```powershell
$env:MYSQL_PWD="minth@888"
& "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -h 127.0.0.1 -P 3306 --default-character-set=utf8mb4 < database\migrate_2026-10-29_operation_log.sql
```
Expected: 无报错；`SELECT COUNT(*) FROM sys_oper_log` 为 0；`SELECT id,permission_code FROM permission WHERE id IN (78,79)` 两行。

- [ ] **Step 3: 同步 init.sql 并提交**

把同一段 DDL 与权限插入追加到 `database/init.sql` 末尾，然后：

```bash
git add database/migrate_2026-10-29_operation_log.sql database/init.sql
git commit -m "feat(log): 新增操作日志表与查询权限"
```

---

### Task 2: 实体与 Mapper

**Files:**
- Create: `backend/src/main/java/com/example/backend/entity/SysOperLog.java`
- Create: `backend/src/main/java/com/example/backend/entity/OperLogSummary.java`
- Create: `backend/src/main/java/com/example/backend/mapper/SysOperLogMapper.java`

**Interfaces:**
- Produces:
  - `int SysOperLogMapper.insert(SysOperLog row)`
  - `long count(String module, String action, String keyword, String bizNo, Integer status, LocalDateTime from, LocalDateTime to)`
  - `List<OperLogSummary> selectPage(... , int offset, int size)`
  - `SysOperLog findById(Long id)`
  - `List<String> distinctModules()` / `List<String> distinctActions(String module)`

- [ ] **Step 1: 实体**

`SysOperLog` 字段与表一一对应（`id, module, action, bizType, bizId, bizNo, operatorId, operatorName, operatorRealName, operatorType, requestMethod, requestUrl, classMethod, requestParams, responseBody, status, errorMsg, costMs, clientIp, userAgent, createTime`），`@Data`。

`OperLogSummary` 为列表专用：`id, module, action, bizType, bizId, bizNo, operatorId, operatorName, operatorRealName, operatorType, requestMethod, requestUrl, status, errorMsg, costMs, clientIp, createTime`（不含 `requestParams`/`responseBody`）。

- [ ] **Step 2: Mapper（注解 + `<script>` 动态条件）**

```java
@Mapper
public interface SysOperLogMapper {
    @Insert("INSERT INTO sys_oper_log (module, action, biz_type, biz_id, biz_no, operator_id, operator_name, "
          + "operator_real_name, operator_type, request_method, request_url, class_method, request_params, "
          + "response_body, status, error_msg, cost_ms, client_ip, user_agent) VALUES (#{module}, #{action}, "
          + "#{bizType}, #{bizId}, #{bizNo}, #{operatorId}, #{operatorName}, #{operatorRealName}, #{operatorType}, "
          + "#{requestMethod}, #{requestUrl}, #{classMethod}, #{requestParams}, #{responseBody}, #{status}, "
          + "#{errorMsg}, #{costMs}, #{clientIp}, #{userAgent})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SysOperLog row);
    // count / selectPage / findById / distinctModules / distinctActions 见正文条件写法
}
```

条件：`module='...'`、`action LIKE`、`(operator_name LIKE OR operator_real_name LIKE)`、`biz_no LIKE`、`status=`、`create_time >= from`、`create_time < to`；排序 `ORDER BY id DESC`；分页 `LIMIT #{offset}, #{size}`。

- [ ] **Step 3: 编译**

Run: `cd backend; mvn -q -DskipTests compile`
Expected: BUILD SUCCESS

- [ ] **Step 4: 提交**

```bash
git add backend/src/main/java/com/example/backend/entity/SysOperLog.java backend/src/main/java/com/example/backend/entity/OperLogSummary.java backend/src/main/java/com/example/backend/mapper/SysOperLogMapper.java
git commit -m "feat(log): 操作日志实体与 Mapper"
```

---

### Task 3: 查询服务与接口 + 测试

**Files:**
- Create: `backend/src/main/java/com/example/backend/service/OperationLogService.java`
- Create: `backend/src/main/java/com/example/backend/controller/OperationLogController.java`
- Test: `backend/src/test/java/com/example/backend/service/OperationLogServiceTest.java`
- Test: `backend/src/test/java/com/example/backend/controller/OperationLogControllerTest.java`

**Interfaces:**
- Produces:
  - `Map<String,Object> OperationLogService.list(String module, String action, String operator, String bizNo, Integer status, LocalDateTime from, LocalDateTime to, PageParams pp)`
  - `SysOperLog OperationLogService.detail(Long id)`（不存在抛 `RuntimeException("日志不存在")`）
  - `Map<String,Object> OperationLogService.options()`
- Consumes: `SysOperLogMapper`（Task 2）、`PageParams`.

- [ ] **Step 1: 先写失败测试**

`OperationLogServiceTest`（`@ExtendWith(MockitoExtension.class)`，mock mapper）：
1. `list` 传入筛选条件后 `verify(mapper).count(...)` 与 `verify(mapper).selectPage(...)` 参数一致，返回 `total/list/page/size` 四个键；
2. `detail(404L)` 在 `findById` 返回 null 时抛「日志不存在」；
3. `options()` 返回 `modules`/`actions` 两个键。

`OperationLogControllerTest`（`@WebMvcTest(controllers = OperationLogController.class)` + `@AutoConfigureMockMvc(addFilters = false)`，mock `OperationLogService`/`JwtTokenProvider`/`CustomUserDetailsService`）：
- `GET /api/operation-logs?module=派单管理&status=1` 返回 `$.code=200`；
- `GET /api/operation-logs/9` 返回 `$.data.id=9`；
- `from` 传 `2026-10-01 00:00:00` 能被解析（`@DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")`）。

- [ ] **Step 2: 运行确认失败**

Run: `cd backend; mvn -q -Dtest=OperationLogServiceTest,OperationLogControllerTest test`
Expected: 编译失败/用例失败（类不存在）。

- [ ] **Step 3: 实现 Service 与 Controller**

Controller 三个端点全部加 `@PreAuthorize("hasAuthority('log:query')")`，异常按现有控制器风格 `try/catch → Result.error(e.getMessage())`：

```java
@GetMapping
public Result<Map<String, Object>> list(
        @RequestParam(required = false) String module,
        @RequestParam(required = false) String action,
        @RequestParam(required = false) String operator,
        @RequestParam(required = false) String bizNo,
        @RequestParam(required = false) Integer status,
        @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime from,
        @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime to,
        @RequestParam(defaultValue = "1") int page,
        @RequestParam(defaultValue = "10") int size) { ... }

@GetMapping("/{id}") public Result<SysOperLog> detail(@PathVariable Long id)
@GetMapping("/options") public Result<Map<String, Object>> options()
```

- [ ] **Step 4: 测试通过**

Run: `cd backend; mvn -q -Dtest=OperationLogServiceTest,OperationLogControllerTest test`
Expected: 全部 PASS。

- [ ] **Step 5: 提交**

```bash
git add backend/src/main/java/com/example/backend/service/OperationLogService.java backend/src/main/java/com/example/backend/controller/OperationLogController.java backend/src/test/java/com/example/backend/service/OperationLogServiceTest.java backend/src/test/java/com/example/backend/controller/OperationLogControllerTest.java
git commit -m "feat(log): 操作日志查询服务与接口"
```

---

### Task 4: 注解、脱敏工具与切面

**Files:**
- Create: `backend/src/main/java/com/example/backend/annotation/OperationLog.java`
- Create: `backend/src/main/java/com/example/backend/aspect/LogPayloadSanitizer.java`
- Create: `backend/src/main/java/com/example/backend/aspect/OperationLogAspect.java`
- Test: `backend/src/test/java/com/example/backend/aspect/LogPayloadSanitizerTest.java`
- Test: `backend/src/test/java/com/example/backend/aspect/OperationLogAspectTest.java`

**Interfaces:**
- Produces:
  - `@OperationLog(module, action, bizType, bizNo, operatorName)`
  - `String LogPayloadSanitizer.sanitize(Object value, int maxLength)` — 序列化 + 脱敏 + 截断
  - `String LogPayloadSanitizer.sanitizeArgs(MethodSignature sig, Object[] args, boolean[] skipped)` — 组装 `{参数名: 值}` 并处理文件/请求对象
  - `OperationLogAspect.around(ProceedingJoinPoint pjp, OperationLog ann)` — 采集并落库
- Consumes: `SysOperLogMapper`、`UserMapper`、`DispatchOrderMapper`、`ObjectMapper`.

- [ ] **Step 1: 先写脱敏工具测试**

`LogPayloadSanitizerTest`：
1. `{"username":"admin","password":"123456"}` → 输出不含 `123456`，含 `***`；
2. 嵌套 `{"dto":{"token":"abc"}}` 同样被遮蔽；
3. 超长字符串按 `maxLength` 截断并含 `...(truncated)`；
4. `MultipartFile` 只输出 `fileName`/`size`；
5. 不可序列化对象返回 `"[unserializable]"`。

- [ ] **Step 2: 写切面测试**

`OperationLogAspectTest`（Mockito mock mapper/userMapper/orderMapper；`MockHttpServletRequest` 通过 `RequestContextHolder.setRequestAttributes`）：
1. 正常返回 `Result.success(...)` → 捕获 `insert` 的实体，断言 `module/action/requestUrl/status=1/operatorName/costMs!=null`；
2. 返回 `Result.error("xxx")` → `status=0`、`errorMsg="xxx"`；
3. 抛异常 → `status=0`、异常被继续抛出、`errorMsg` 有值；
4. `insert` 抛异常 → 业务返回值不受影响（不抛出）；
5. `bizType="dispatch_order"` 且返回 `Result<DispatchOrder>` → `bizNo` 等于该单 `orderNo`；
6. 无登录态（`SecurityContextHolder.clearContext()`）且注解 `operatorName="#request.username"` → `operatorName` 取该值。

- [ ] **Step 3: 运行确认失败**

Run: `cd backend; mvn -q -Dtest=LogPayloadSanitizerTest,OperationLogAspectTest test`
Expected: 编译失败（类不存在）。

- [ ] **Step 4: 实现三件套**

要点（完整实现按设计文档）：
- `@Around("@annotation(ann)")`；进入前取 `CustomUserDetails`、`HttpServletRequest`、IP（`X-Forwarded-For` 首个 → `X-Real-IP` → `remoteAddr`）、UA。
- `operator_type`：URI 含 `/api/mobile/` → `MOBILE`，否则 `PC`。
- 实时姓名：`userMapper.findById(id)` 取 `realName`，异常忽略。
- `biz_no`：`dispatch_order` 时先看返回值里的 `DispatchOrder.orderNo`，否则按数字 id 回查 `dispatchOrderMapper.findById(id).getOrderNo()`。
- 写入：`try { mapper.insert(row); } catch (Exception e) { log.warn("操作日志写入失败", e); }`。
- 参数名：`DefaultParameterNameDiscoverer`，同时注册 `#p0..#pN` 别名；SpEL 用 `StandardEvaluationContext`。

- [ ] **Step 5: 测试通过**

Run: `cd backend; mvn -q -Dtest=LogPayloadSanitizerTest,OperationLogAspectTest test`
Expected: 全部 PASS。

- [ ] **Step 6: 提交**

```bash
git add backend/src/main/java/com/example/backend/annotation backend/src/main/java/com/example/backend/aspect backend/src/test/java/com/example/backend/aspect
git commit -m "feat(log): 操作日志注解与采集切面"
```

---

### Task 5: 全部写接口标注

**Files (Modify):** 14 个控制器（见 File Structure）。

**Interfaces:**
- Consumes: `@OperationLog`（Task 4）。

- [ ] **Step 1: 逐个控制器加注解**

规则示例：

```java
@PostMapping("/{id}/assign")
@OperationLog(module = "派单管理", action = "派单", bizType = "dispatch_order", bizNo = "#id")
@PreAuthorize("hasAuthority('dispatch:dispatch')")
public Result<DispatchOrder> assign(@PathVariable Long id, @Valid @RequestBody AssignDispatchRequest request) { ... }
```

- 移动端控制器统一 `module = "救援执行"`，`operator_type` 由切面按 URI 自动判定。
- 登录：`@OperationLog(module = "认证", action = "登录", operatorName = "#request.username")`。
- 工单相关：`bizType = "dispatch_order"`，`bizNo = "#id"` / `"#orderId"` / 创建接口留空（切面从返回值取）。
- 媒体上传：`bizNo` 留空即可，切面自动把 `MultipartFile` 记成文件名。

- [ ] **Step 2: 自查覆盖率**

Run:
```powershell
Select-String -Path backend\src\main\java\com\example\backend\controller\*.java -Pattern "@(Post|Put|Delete|Patch)Mapping"
```
逐条核对其下方 3 行内是否有 `@OperationLog`，允许的唯一例外：`ReportController`（只读）。

- [ ] **Step 3: 全量测试**

Run: `cd backend; mvn -q test`
Expected: 全部通过（现有 255 个用例 + 新增用例）。

- [ ] **Step 4: 提交**

```bash
git add backend/src/main/java/com/example/backend/controller
git commit -m "feat(log): 为全部写接口接入操作日志"
```

---

### Task 6: 前端页面与导航

**Files:**
- Create: `frontend/src/api/operationLog.js`
- Create: `frontend/src/views/log/OperationLogList.vue`
- Modify: `frontend/src/router/index.js`
- Modify: `frontend/src/App.vue`

**Interfaces:**
- Consumes: `GET /api/operation-logs`、`/{id}`、`/options`。

- [ ] **Step 1: API 模块**

```js
import request from '../utils/request'

export function listLogs(params) {
  return request.get('/operation-logs', { params })
}
export function getLog(id) {
  return request.get(`/operation-logs/${id}`)
}
export function getLogOptions() {
  return request.get('/operation-logs/options')
}
```

- [ ] **Step 2: 列表页**

结构与 `DictList.vue` 一致：筛选区（模块 select、操作 input、工单号 input、操作人 input、结果 select、起止时间 `datetime-local`）、表格、`PaginationBar`、详情弹窗（基本信息 + 入参 / 响应 / 错误三个 `<pre>`）。请求参数把 `datetime-local` 的 `T` 换成空格再提交。

- [ ] **Step 3: 路由与导航**

`router/index.js`：

```js
{
  path: '/operation-logs',
  name: 'OperationLogList',
  component: () => import('../views/log/OperationLogList.vue'),
  meta: { permissions: ['log:manage'] }
}
```

`App.vue`：在「字典管理」之后加入 `<router-link v-auth="'log:manage'" to="/operation-logs" class="nav-item" active-class="active">` + `<span class="nav-ico">志</span>` + `操作日志`，并在页面标题映射表加 `'/operation-logs': '操作日志'`。

- [ ] **Step 4: 构建**

Run: `cd frontend; npm run build`
Expected: 构建成功。

- [ ] **Step 5: 提交**

```bash
git add frontend/src/api/operationLog.js frontend/src/views/log/OperationLogList.vue frontend/src/router/index.js frontend/src/App.vue
git commit -m "feat(log): PC 端操作日志页面"
```

---

### Task 7: 端到端冒烟

- [ ] **Step 1: 启动后端与新前端**

按现有方式启动 MySQL；`cd backend; mvn spring-boot:run`；`cd frontend; npm run dev`。

- [ ] **Step 2: 触发写操作**

用 admin 登录拿 token，调用一次派单接口（或从 PC 页面操作一次），随后：

```sql
SELECT id, module, action, biz_no, operator_name, status, cost_ms, create_time
FROM sys_oper_log ORDER BY id DESC LIMIT 5;
```
Expected: 新增记录，`biz_no` 为 `RO2026...`，`request_params` 不含明文密码。

- [ ] **Step 3: 页面验证**

打开 `/operation-logs`，按工单号筛选能查到刚产生的记录，点「详情」能看到入参与响应。

- [ ] **Step 4: 提交与收尾**

```bash
git add -A
git commit -m "feat(log): 操作日志端到端验证与收尾"
```

---

## Self-Review

- **Spec coverage：** 表结构(1)、权限(1)、查询 API(3)、采集链路/脱敏/截断/工单号(4)、全写接口覆盖(5)、前端(6)、验证(7)——设计文档各节均有对应任务。
- **Placeholder scan：** 任务步骤均给出具体文件、SQL、注解示例与命令；无 TBD。
- **Type consistency：** `OperationLog` 注解属性 `module/action/bizType/bizNo/operatorName` 在切面与控制器中命名一致；`PageParams.toResult` 返回键 `list/total/page/size` 与前端读取一致。
