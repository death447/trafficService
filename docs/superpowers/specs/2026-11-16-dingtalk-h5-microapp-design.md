# 钉钉 H5 微应用适配设计

日期：2026-11-16  
状态：已确认（用户批准）

## 背景

移动端 `mobile-rescuer` 当前为 uni-app H5：账号密码登录，定位走浏览器 Geolocation，扫码走 `html5-qrcode`，拍照走 `uni.chooseImage`。业务已覆盖施救 / 停车场 / 交警三套工作台，但未接入钉钉。

单位希望将移动端挂到**钉钉工作台**，在手机钉钉内正常使用；同时保留普通浏览器 H5 可用。

## 目标

1. 以钉钉企业自建 **H5 微应用**形式挂工作台，手机钉钉可打开并使用现有三套工作台。
2. **免登优先**：已绑定用户打开应用后直接进入工作台；失败或非钉钉环境回退账号密码登录。
3. **首次绑定**：未绑定用户在钉钉内输入一次本系统用户名+密码完成绑定，之后免登。
4. 钉钉内 **定位 / 扫码 / 拍照** 走钉钉 JSAPI；浏览器保持现有能力，不回退。
5. 登录成功后仍使用现有 JWT + permissions + workspace 模型，业务 API 尽量不动。

## 非目标

- 不做钉钉小程序。
- 不做按手机号自动建用户或自动匹配绑定。
- 不做钉钉分享、通讯录选人、钉盘等扩展能力。
- 不改 PC 派单等业务流程。
- 不做多企业 / 多应用租户模型。
- 退出登录不解绑。

## 关键决策

| 决策点 | 结论 | 理由 |
|---|---|---|
| 运行形态 | 钉钉工作台 H5 微应用 | 用户明确；与现有 uni-app H5 最贴 |
| 实现路径 | 在现有 `mobile-rescuer` 上加钉钉适配层 | 复用页面；双环境维护成本最低 |
| 登录策略 | 免登优先，失败回账号密码 | 生产常用；兼顾联调与降级 |
| 绑定策略 | 首次输本系统账号密码绑定 | 账号已在系统建好；避免通讯录手机号权限依赖 |
| 设备能力 | 钉钉内 JSAPI；浏览器走现有逻辑 | 工作台内权限与体验更稳，且兼容浏览器 |
| 会话模型 | 仍发本系统 JWT | 业务接口与 RBAC 零改或少改 |
| 应用拆分 | 一个 H5 应用服务三角色工作台 | 与现网「按权限进工作台」一致 |

## 整体架构

```
手机钉钉工作台 ──► H5 微应用（mobile-rescuer build:h5）
普通浏览器     ──► 同一套 H5
        │
        ▼
后端 /api（JWT 不变）
  ├── 现有 /api/auth/login
  └── 新增 /api/auth/dingtalk/*（免登、绑定、JSAPI 签名、解绑）
```

- 钉钉开放平台：配置首页 URL、可信域名、JSAPI 权限；凭证仅存后端。
- 前端：`dingtalk` 适配层负责环境检测、免登、JSAPI；页面通过统一封装调用定位/扫码/选图。
- 后端：用 `authCode` 换钉钉 `userid`，查绑定后签发与现网相同的 `LoginResponse`（token、permissions、roles）。

## 登录与绑定

### 钉钉内、已绑定

1. 打开应用 → 检测钉钉环境并完成 JSAPI 就绪。
2. 获取 `authCode` → `POST /api/auth/dingtalk/login`。
3. 后端换 `userid` → 查已绑定且启用的系统用户 → 返回 JWT。
4. 前端按现有 `resolveLoginTarget` 进入工作台或工作台选择页；施救工作台按现规则启动 GPS。

### 钉钉内、未绑定（首次）

1. 免登接口返回明确「未绑定」业务码/消息。
2. 进入绑定页：输入本系统用户名 + 密码。
3. `POST /api/auth/dingtalk/bind`（`authCode` + 用户名 + 密码）。
4. 后端校验账号密码（与现登录同一套认证）→ 写入绑定 → 返回 JWT → 进工作台。

### 降级

- 钉钉免登/JSAPI 失败，或运行在普通浏览器：使用现有登录页与 `/api/auth/login`。
- 无移动端权限时行为与现网一致（提示「无移动端权限」）。

### 退出与解绑

- **退出登录**：清除本地 token/会话，回到登录页；**不解绑**。
- **解绑**：
  - 移动端「我的」：已登录且已绑定可解除钉钉绑定；解绑后下次进钉钉需重新绑定。
  - PC 用户管理：展示是否已绑钉钉，支持管理员解绑（换人/换机）。

### 绑定约束

- 一个系统用户最多绑定一个钉钉 `userid`。
- 一个钉钉 `userid` 最多绑定一个系统用户。
- 绑定冲突时返回明确错误（已被他人绑定 / 本账号已绑其他钉钉号）。

## 数据模型

在 `user` 表增加：

| 字段 | 类型 | 说明 |
|---|---|---|
| `dingtalk_userid` | VARCHAR(64) NULL | 钉钉用户 userid，唯一 |
| `dingtalk_bound_at` | DATETIME NULL | 绑定时间 |

索引：`uk_dingtalk_userid(dingtalk_userid)`（唯一，允许多个 NULL，视 MySQL 版本与现有规范处理）。

不新增独立绑定表（本期一对一足够）。

## API（后端）

前缀：`/api/auth/dingtalk`

| 方法 | 路径 | 鉴权 | 说明 |
|---|---|---|---|
| POST | `/login` | 无 | body: `{ authCode }`；已绑定返回 `code=200` + `LoginResponse`；未绑定返回 `code=40401`（或项目统一业务码），`message` 明示未绑定，无 token |
| POST | `/bind` | 无 | body: `{ authCode, username, password }`；校验后绑定并返回 `LoginResponse` |
| POST | `/unbind` | 需登录 | 当前用户解除自己的钉钉绑定 |
| GET | `/jsapi-config` | 匿名可访问（仅返回签名，无用户隐私） | query: 当前页完整 `url`（H5 为 hash 路由时按钉钉文档截取签名用 URL）；返回 `agentId/corpId/timeStamp/nonceStr/signature` 等 `dd.config` 字段 |
| PUT/DELETE | PC 用户管理解绑 | 需现有用户管理权限 | 例如 `DELETE /api/user/{id}/dingtalk-bind`：管理员清空该用户 `dingtalk_userid` |

配置（示例）：

```yaml
app:
  dingtalk:
    enabled: true
    corp-id: ${DINGTALK_CORP_ID:}
    app-key: ${DINGTALK_APP_KEY:}
    app-secret: ${DINGTALK_APP_SECRET:}
    agent-id: ${DINGTALK_AGENT_ID:}
```

`enabled=false` 时钉钉相关接口返回明确不可用；不影响现有账号密码登录。

操作日志：对 `/login`、`/bind`、`/unbind` 及 PC 解绑打 `@OperationLog`；密码与 secret 脱敏。

## 前端适配

### 模块划分

| 模块 | 职责 |
|---|---|
| `utils/dingtalk/env.js` | 是否钉钉环境、是否已 ready |
| `utils/dingtalk/jsapi.js` | 拉取签名、`dd.config`、封装定位/扫码/选图 |
| `utils/dingtalk/auth.js` | 取 authCode、免登、跳转绑定/登录 |
| 扩展 `scanCode.js` | 钉钉内走 JSAPI 扫码，否则现逻辑 |
| 扩展 `locationReporter.js` 等 | 钉钉内走 JSAPI 定位 |
| 抽 `chooseImage` 适配 | 现场/入库等选图统一入口 |
| 登录/绑定页 | 钉钉启动编排；新增绑定页 |
| 「我的」 | 展示绑定状态、解绑入口 |

### 能力对照

| 能力 | 钉钉内 | 普通浏览器 H5 |
|---|---|---|
| 定位 | 钉钉定位 JSAPI | 现有 Geolocation / 现逻辑 |
| 扫码 | 钉钉扫码 JSAPI | `html5-qrcode` / 现 `scanCode` |
| 拍照选图 | 钉钉选图/相机 JSAPI | `uni.chooseImage` |
| 上传 | 现有 `uploadFile` + JWT | 同左 |

失败兜底与现网一致：无法定位时可手动签到（规则不放宽）；扫码失败可手输 `RV:{id}` 或扣押编号。

JSAPI 具体 SDK（旧版 `dd` 或新版官方 npm 包）在实现计划中按钉钉当前文档选定；本设计只要求：可完成鉴权，并可稳定调用定位、扫码、选图。

## 配置与上线

### 钉钉开放平台（人工）

- 创建企业自建 H5 微应用，配置首页为 H5 部署地址。
- 配置可信域名、JSAPI 权限（定位、扫码、相机/相册等）。
- 将 CorpId / AppKey / AppSecret / AgentId 交给后端环境变量。

### 部署

- 继续 `npm run build:h5`，产物部署到 HTTPS 域名（钉钉要求）。
- 后端需能访问钉钉开放 API。
- 三角色共用一个微应用，不按角色拆应用。

## 验收标准

1. 钉钉内已绑定用户：打开应用免登进入对应工作台。
2. 钉钉内未绑定用户：引导绑定，成功后进入工作台，再次打开免登。
3. 免登失败或普通浏览器：账号密码登录可用，工作台与权限行为与现网一致。
4. 钉钉内：GPS 上报/签到定位、扫码绑车与查吊牌、现场/入库拍照上传可用。
5. 普通浏览器：定位/扫码/拍照不劣于现网。
6. 用户可自行解绑；管理员可在 PC 解绑；退出登录不解绑。
7. `app.dingtalk.enabled=false` 时不影响现有登录与业务。

## 风险与注意

- 钉钉 JSAPI 鉴权对 URL 敏感（hash 路由需按文档取签名 URL）。
- 钉钉 WebView 与普通浏览器行为差异需真机联调。
- 凭证泄露风险：仅后端持有 AppSecret；前端只拿短期签名配置。
- 绑定冲突与账号停用：免登时需校验用户 `status` 与移动端权限。
