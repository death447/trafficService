# 钉钉 H5 微应用适配 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将现有 `mobile-rescuer` H5 挂到钉钉工作台：免登优先 + 首次账号绑定，钉钉内定位/扫码/拍照走 JSAPI，普通浏览器保持现有能力。

**Architecture:** 后端新增钉钉配置、OAPI 客户端（accessToken / userid / jsapiTicket）、免登·绑定·解绑·JSAPI 签名接口；`user` 表增加 `dingtalk_userid`。前端引入 `dingtalk-jsapi`，增加 `utils/dingtalk/*` 适配层与绑定页；登录启动编排检测钉钉环境；扫码/定位/选图统一走适配入口。会话仍发本系统 JWT。

**Tech Stack:** Spring Boot 3.2 / Java 17 / MyBatis 注解 Mapper / MySQL 8 / Spring Security / Vue3 uni-app H5 / `dingtalk-jsapi` / JUnit 5 + Mockito / Node `node:test`（移动端纯函数）。

**Spec:** `docs/superpowers/specs/2026-11-16-dingtalk-h5-microapp-design.md`

## Global Constraints

- 数据库：`vue_springboot_system`，utf8mb4；迁移放 `database/migrate_YYYY-MM-DD_<主题>.sql`，可重复执行；同步改 `database/init.sql`。
- 后端统一 `Result<T>`；实体 Lombok `@Data`；驼峰 + `map-underscore-to-camel-case`。
- 钉钉 `AppSecret` 仅后端配置（环境变量），禁止写入前端。
- 未绑定业务码固定为 **`40401`**（`Result.error(40401, "未绑定钉钉账号")`）。
- 写接口加 `@OperationLog`，密码/secret 脱敏。
- 移动端页面文案中文；浏览器 H5 行为不得回退。
- `app.dingtalk.enabled=false` 时钉钉接口明确失败，账号密码登录不受影响。
- 代码注释与界面文案统一中文。

---

## File Structure

**新增（数据库）**
- `database/migrate_2026-11-16_dingtalk_bind.sql`

**新增（后端）**
- `backend/src/main/java/com/example/backend/config/DingTalkProperties.java`
- `backend/src/main/java/com/example/backend/dingtalk/DingTalkClient.java` — OAPI HTTP（gettoken / getuserinfo / get_jsapi_ticket）
- `backend/src/main/java/com/example/backend/dingtalk/DingTalkJsapiSign.java` — 签名纯函数
- `backend/src/main/java/com/example/backend/dto/DingTalkLoginRequest.java`
- `backend/src/main/java/com/example/backend/dto/DingTalkBindRequest.java`
- `backend/src/main/java/com/example/backend/dto/DingTalkJsapiConfigResponse.java`
- `backend/src/main/java/com/example/backend/dto/DingTalkClientConfigResponse.java`
- `backend/src/main/java/com/example/backend/service/DingTalkAuthService.java`
- `backend/src/main/java/com/example/backend/controller/DingTalkAuthController.java`
- `backend/src/test/java/com/example/backend/dingtalk/DingTalkJsapiSignTest.java`
- `backend/src/test/java/com/example/backend/service/DingTalkAuthServiceTest.java`
- `backend/src/test/java/com/example/backend/controller/DingTalkAuthControllerTest.java`

**修改（后端）**
- `backend/src/main/resources/application.yml` — `app.dingtalk.*`
- `backend/src/main/java/com/example/backend/entity/User.java` — 绑定字段
- `backend/src/main/java/com/example/backend/mapper/UserMapper.java` — 查询/更新绑定
- `backend/src/main/java/com/example/backend/dto/MeResponse.java` — `dingtalkBound`
- `backend/src/main/java/com/example/backend/service/AuthService.java` — `toMe` 填绑定标记
- `backend/src/main/java/com/example/backend/config/SecurityConfig.java` — permitAll 钉钉匿名接口
- `backend/src/main/java/com/example/backend/controller/UserController.java` — 管理员解绑
- `backend/src/main/java/com/example/backend/service/UserService.java` — 解绑实现
- `database/init.sql` — `user` 表字段

**新增（移动端）**
- `mobile-rescuer/src/utils/dingtalk/env.js`
- `mobile-rescuer/src/utils/dingtalk/jsapi.js`
- `mobile-rescuer/src/utils/dingtalk/auth.js`
- `mobile-rescuer/src/utils/chooseImage.js`
- `mobile-rescuer/src/api/dingtalk.js`
- `mobile-rescuer/src/pages/login/bind.vue`
- `mobile-rescuer/src/utils/dingtalk/env.test.cjs`

**修改（移动端）**
- `mobile-rescuer/package.json` — 依赖 `dingtalk-jsapi`
- `mobile-rescuer/src/pages.json` — 注册绑定页
- `mobile-rescuer/src/pages/login/index.vue` — 钉钉启动编排
- `mobile-rescuer/src/utils/scanCode.js`
- `mobile-rescuer/src/utils/locationReporter.js`
- `mobile-rescuer/src/pages/task/scene.vue`、`park.vue` — 改用 `chooseImage`
- `mobile-rescuer/src/pages/mine/index.vue` — 绑定状态/解绑
- `mobile-rescuer/src/api/auth.js` — 如需扩展
- `mobile-rescuer/.env.example`、`mobile-rescuer/README.md`

**修改（PC）**
- `frontend/src/api/user.js` — 解绑 API
- `frontend/src/views/user/UserList.vue` — 钉钉列 + 解绑按钮

---

### Task 1: 数据库绑定字段

**Files:**
- Create: `database/migrate_2026-11-16_dingtalk_bind.sql`
- Modify: `database/init.sql`（`user` 表定义）

**Interfaces:**
- Produces: `user.dingtalk_userid` VARCHAR(64) NULL UNIQUE；`user.dingtalk_bound_at` DATETIME NULL

- [ ] **Step 1: 写迁移脚本**

```sql
-- 钉钉账号绑定（2026-11-16）
USE vue_springboot_system;

SET @c := (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'user' AND COLUMN_NAME = 'dingtalk_userid'
);
SET @sql := IF(@c = 0,
  'ALTER TABLE `user` ADD COLUMN `dingtalk_userid` VARCHAR(64) DEFAULT NULL COMMENT ''钉钉 userid'' AFTER `status`, ADD COLUMN `dingtalk_bound_at` DATETIME DEFAULT NULL COMMENT ''钉钉绑定时间'' AFTER `dingtalk_userid`, ADD UNIQUE KEY `uk_dingtalk_userid` (`dingtalk_userid`)',
  'SELECT 1');
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
```

- [ ] **Step 2: 同步 `init.sql` 的 `user` 表**

在 `status` 字段后增加：

```sql
  `dingtalk_userid` VARCHAR(64) DEFAULT NULL COMMENT '钉钉 userid',
  `dingtalk_bound_at` DATETIME DEFAULT NULL COMMENT '钉钉绑定时间',
```

并在 UNIQUE KEY 中增加：`UNIQUE KEY `uk_dingtalk_userid` (`dingtalk_userid`)`。

- [ ] **Step 3: 执行迁移（本地）**

Run: 使用项目习惯方式执行 `database/migrate_2026-11-16_dingtalk_bind.sql`（如 `mysql-console.bat` 或 mysql 客户端）。  
Expected: 列与唯一索引存在；重复执行不报错。

- [ ] **Step 4: Commit**

```bash
git add database/migrate_2026-11-16_dingtalk_bind.sql database/init.sql
git commit -m "feat(db): add user dingtalk bind columns"
```

---

### Task 2: 用户实体 / Mapper 支持绑定字段

**Files:**
- Modify: `backend/src/main/java/com/example/backend/entity/User.java`
- Modify: `backend/src/main/java/com/example/backend/mapper/UserMapper.java`
- Modify: `backend/src/main/java/com/example/backend/dto/MeResponse.java`
- Modify: `backend/src/main/java/com/example/backend/service/AuthService.java`

**Interfaces:**
- Produces:
  - `User.dingtalkUserid: String`、`User.dingtalkBoundAt: LocalDateTime`
  - `UserMapper.findByDingtalkUserid(String)`、`clearDingtalkBind(Long userId)`、`bindDingtalk(Long userId, String dingtalkUserid)`
  - `MeResponse.dingtalkBound: Boolean`
- Consumes: Task 1 表结构

- [ ] **Step 1: 扩展 `User`**

```java
private String dingtalkUserid;
private LocalDateTime dingtalkBoundAt;
```

- [ ] **Step 2: 扩展 `UserMapper`**

```java
@Select("SELECT * FROM user WHERE dingtalk_userid = #{dingtalkUserid}")
User findByDingtalkUserid(String dingtalkUserid);

@Update("UPDATE user SET dingtalk_userid = #{dingtalkUserid}, dingtalk_bound_at = NOW() WHERE id = #{userId}")
int bindDingtalk(@Param("userId") Long userId, @Param("dingtalkUserid") String dingtalkUserid);

@Update("UPDATE user SET dingtalk_userid = NULL, dingtalk_bound_at = NULL WHERE id = #{userId}")
int clearDingtalkBind(Long userId);
```

注意：现有 `update(User)` SQL **不要**误清绑定字段；绑定只走 `bindDingtalk` / `clearDingtalkBind`。若后续改通用 `update`，须显式保留 `dingtalk_userid`。

- [ ] **Step 3: `MeResponse` + `AuthService.toMe`**

```java
// MeResponse
private Boolean dingtalkBound;

// toMe
.dingtalkBound(user.getDingtalkUserid() != null && !user.getDingtalkUserid().isBlank())
```

- [ ] **Step 4: Commit**

```bash
git add backend/src/main/java/com/example/backend/entity/User.java \
  backend/src/main/java/com/example/backend/mapper/UserMapper.java \
  backend/src/main/java/com/example/backend/dto/MeResponse.java \
  backend/src/main/java/com/example/backend/service/AuthService.java
git commit -m "feat(user): persist and expose dingtalk bind fields"
```

---

### Task 3: 钉钉配置、签名工具与 OAPI 客户端

**Files:**
- Create: `DingTalkProperties.java`、`DingTalkJsapiSign.java`、`DingTalkClient.java`
- Modify: `application.yml`
- Test: `DingTalkJsapiSignTest.java`

**Interfaces:**
- Produces:
  - `DingTalkProperties`: `enabled`, `corpId`, `appKey`, `appSecret`, `agentId`
  - `DingTalkJsapiSign.sign(ticket, nonceStr, timeStamp, url): String`（SHA-256 hex，明文 `jsapi_ticket=...&noncestr=...&timestamp=...&url=...`；`url` 为去掉 `#` 及之后的当前页 URL）
  - `DingTalkClient.getAccessToken(): String`
  - `DingTalkClient.getUserIdByAuthCode(String authCode): String`
  - `DingTalkClient.getJsapiTicket(): String`
- 启用时缺配置抛明确异常；`enabled=false` 时调用方在 Service 层拦截。

- [ ] **Step 1: 写失败单测（签名）**

```java
@Test
void sign_matchesKnownVector() {
  // 用固定 ticket/nonce/timestamp/url 计算一次，断言结果稳定
  String s = DingTalkJsapiSign.sign("ticket", "nonce", "1234567890", "https://example.com/h5/");
  assertNotNull(s);
  assertEquals(64, s.length()); // sha256 hex
  assertEquals(s, DingTalkJsapiSign.sign("ticket", "nonce", "1234567890", "https://example.com/h5/"));
}

@Test
void stripHash_forSignUrl() {
  assertEquals("https://example.com/h5/",
      DingTalkJsapiSign.normalizeUrl("https://example.com/h5/#/pages/login/index"));
}
```

- [ ] **Step 2: 运行确认失败**

Run: `cd backend && mvn -q -Dtest=DingTalkJsapiSignTest test`  
Expected: FAIL（类不存在）

- [ ] **Step 3: 实现 Properties / Sign / Client**

`application.yml`：

```yaml
app:
  dingtalk:
    enabled: ${DINGTALK_ENABLED:false}
    corp-id: ${DINGTALK_CORP_ID:}
    app-key: ${DINGTALK_APP_KEY:}
    app-secret: ${DINGTALK_APP_SECRET:}
    agent-id: ${DINGTALK_AGENT_ID:}
```

`DingTalkClient` 使用 `java.net.http.HttpClient` 或 Spring `RestClient`：

- Token: `GET https://oapi.dingtalk.com/gettoken?appkey={appKey}&appsecret={appSecret}`，内存缓存至过期前 5 分钟。
- UserId: `POST https://oapi.dingtalk.com/topapi/v2/user/getuserinfo?access_token=...` body `{"code":authCode}`，取 `result.userid`（若环境仅支持旧接口，可回退 `GET .../user/getuserinfo?access_token=&code=`）。
- Ticket: `GET https://oapi.dingtalk.com/get_jsapi_ticket?access_token=...`，同样短时缓存。

`@EnableConfigurationProperties(DingTalkProperties.class)` 挂到已有配置类或新建。

- [ ] **Step 4: 跑通签名测试**

Run: `mvn -q -Dtest=DingTalkJsapiSignTest test`  
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add backend/src/main/java/com/example/backend/config/DingTalkProperties.java \
  backend/src/main/java/com/example/backend/dingtalk/ \
  backend/src/main/resources/application.yml \
  backend/src/test/java/com/example/backend/dingtalk/DingTalkJsapiSignTest.java
git commit -m "feat(dingtalk): add config, jsapi sign and oapi client"
```

---

### Task 4: 免登 / 绑定 / 自解绑 / 客户端配置 / JSAPI 签名 API

**Files:**
- Create: DTOs、`DingTalkAuthService.java`、`DingTalkAuthController.java`
- Modify: `SecurityConfig.java`
- Test: `DingTalkAuthServiceTest.java`、`DingTalkAuthControllerTest.java`

**Interfaces:**
- Produces HTTP:
  - `GET /api/auth/dingtalk/client-config` → `{ enabled, corpId, clientId, agentId }`（`clientId`=appKey；无 secret）
  - `GET /api/auth/dingtalk/jsapi-config?url=` → `{ agentId, corpId, timeStamp, nonceStr, signature, type:0 }`
  - `POST /api/auth/dingtalk/login` body `{ authCode }` → 200+`LoginResponse` 或 `40401` 未绑定
  - `POST /api/auth/dingtalk/bind` body `{ authCode, username, password }` → `LoginResponse`
  - `POST /api/auth/dingtalk/unbind` 需登录 → 清空当前用户绑定
- Consumes: Task 2 Mapper、Task 3 Client、现有 `JwtTokenProvider` / `AuthenticationManager`（绑定校验密码）

**登录成功构造 `LoginResponse`：** 复用 `AuthService.login` 的权限/角色组装逻辑——建议在 `AuthService` 抽出 `toLoginResponse(User)` / `toLoginResponse(CustomUserDetails)`，免登与密码登录共用。

- [ ] **Step 1: 写 Service 单测（Mock Client + Mapper）**

覆盖：

1. `enabled=false` → 抛/返回「钉钉登录未启用」
2. `login`：userid 已绑定且 status=1 → 返回 token
3. `login`：userid 无绑定 → 业务上由 Controller 返回 40401（Service 抛 `DingTalkNotBoundException` 或返回 Optional.empty）
4. `login`：用户停用 → 错误「账号已停用」
5. `bind`：密码正确、双方均未冲突 → 绑定成功
6. `bind`：userid 已被他人绑定 → 错误
7. `bind`：本账号已绑其他 userid → 错误
8. `unbind`：清空绑定

- [ ] **Step 2: 跑测确认失败**

Run: `mvn -q -Dtest=DingTalkAuthServiceTest test`  
Expected: FAIL

- [ ] **Step 3: 实现 Service + Controller + Security**

`SecurityConfig` permitAll：

```java
.requestMatchers(
    "/api/auth/login",
    "/api/auth/dingtalk/login",
    "/api/auth/dingtalk/bind",
    "/api/auth/dingtalk/client-config",
    "/api/auth/dingtalk/jsapi-config",
    "/api/hello"
).permitAll()
```

Controller 示例：

```java
@RestController
@RequestMapping("/api/auth/dingtalk")
public class DingTalkAuthController {
  @GetMapping("/client-config")
  public Result<DingTalkClientConfigResponse> clientConfig() { ... }

  @GetMapping("/jsapi-config")
  public Result<DingTalkJsapiConfigResponse> jsapiConfig(@RequestParam String url) { ... }

  @PostMapping("/login")
  @OperationLog(module = "认证", action = "钉钉免登")
  public Result<LoginResponse> login(@Valid @RequestBody DingTalkLoginRequest req) {
    try {
      return Result.success(dingTalkAuthService.login(req.getAuthCode()));
    } catch (DingTalkNotBoundException e) {
      return Result.error(40401, e.getMessage());
    }
  }

  @PostMapping("/bind")
  @OperationLog(module = "认证", action = "钉钉绑定", operatorName = "#request.username")
  public Result<LoginResponse> bind(@Valid @RequestBody DingTalkBindRequest request) { ... }

  @PostMapping("/unbind")
  @OperationLog(module = "认证", action = "解除钉钉绑定")
  public Result<Void> unbind() { ... }
}
```

`jsapi-config`：`normalizeUrl(url)` → ticket → 随机 nonce → `timeStamp=String.valueOf(System.currentTimeMillis()/1000)` → sign。

- [ ] **Step 4: MockMvc 测 40401 与 permitAll**

- [ ] **Step 5: 全部相关测试 PASS 后 Commit**

```bash
git commit -m "feat(dingtalk): auth login bind unbind and jsapi-config APIs"
```

---

### Task 5: PC 管理员解绑 + 列表展示

**Files:**
- Modify: `UserService.java`、`UserController.java`、`frontend/src/api/user.js`、`frontend/src/views/user/UserList.vue`
- Test: 扩展或新增 `UserControllerTest` / `UserServiceTest` 解绑用例

**Interfaces:**
- Produces: `DELETE /api/user/{id}/dingtalk-bind`，`@PreAuthorize("hasAuthority('user:edit')")`，`@OperationLog(module="用户管理", action="解除钉钉绑定", bizNo="#id")`
- 列表/详情中的 `User` 已含 `dingtalkUserid`（SELECT *），前端显示「已绑定/未绑定」，不展示原始 userid 全文也可只显示是否绑定。

- [ ] **Step 1: 后端解绑接口 + 测试**

```java
@DeleteMapping("/{id}/dingtalk-bind")
@OperationLog(module = "用户管理", action = "解除钉钉绑定", bizType = "user", bizNo = "#id")
@PreAuthorize("hasAuthority('user:edit')")
public Result<Void> unbindDingtalk(@PathVariable Long id) {
    userService.clearDingtalkBind(id);
    return Result.success(null);
}
```

- [ ] **Step 2: 前端 API + 表格列「钉钉」+ 解绑按钮（仅已绑定显示）**

```js
export function unbindDingtalk(id) {
  return request.delete(`/user/${id}/dingtalk-bind`)
}
```

- [ ] **Step 3: Commit**

```bash
git commit -m "feat(user): admin unbind dingtalk account"
```

---

### Task 6: 移动端钉钉环境检测与 API 封装

**Files:**
- Create: `env.js`、`api/dingtalk.js`、`env.test.cjs`
- Modify: `package.json`（`npm install dingtalk-jsapi --save`）
- Modify: `package.json` scripts 如需把 `env.test.cjs` 加入 `test:workspace`

**Interfaces:**
- Produces:
  - `isDingTalk(): boolean` — UA 含 `DingTalk`
  - `getClientConfig()` → 调 `/auth/dingtalk/client-config`
  - `dingtalkLogin(authCode)` / `dingtalkBind({authCode,username,password})` / `dingtalkUnbind()` / `fetchJsapiConfig(url)`

- [ ] **Step 1: 纯函数测试**

```js
// env.test.cjs — 导出可注入 ua 的 detectDingTalk(ua)
test('detect DingTalk UA', () => {
  assert.equal(detectDingTalk('Mozilla/5.0 DingTalk(6.5.35)'), true)
  assert.equal(detectDingTalk('Mozilla/5.0 Chrome'), false)
})
```

- [ ] **Step 2: 实现 `env.js` + `api/dingtalk.js`，安装依赖**

- [ ] **Step 3: Run** `cd mobile-rescuer && npm run test:workspace`  
Expected: PASS（含新测试）

- [ ] **Step 4: Commit**

```bash
git commit -m "feat(mobile): dingtalk env detect and API wrappers"
```

---

### Task 7: JSAPI 就绪、免登取码、能力封装

**Files:**
- Create: `utils/dingtalk/jsapi.js`、`utils/dingtalk/auth.js`、`utils/chooseImage.js`
- Modify: `scanCode.js`、`locationReporter.js`、`pages/task/scene.vue`、`pages/task/park.vue`

**Interfaces:**
- Produces:
  - `ensureDingTalkReady(): Promise<void>` — 非钉钉直接 resolve；钉钉内拉 `jsapi-config`（`url = location.href.split('#')[0]`）后 `dd.config`，`jsApiList` 至少含：定位、扫码、拍照/选图相关 API（按 `dingtalk-jsapi` 文档使用无 `dd.` 前缀名，如 `device.geolocation.get`、`biz.util.scan`、`biz.util.chooseImage`——实现时以当前 SDK 文档为准，封装对外统一）
  - `requestDingTalkAuthCode(): Promise<string>` — `dd.requestAuthCode({ corpId, clientId })` 或旧版 `runtime.permission.requestAuthCode`
  - `getLocation(): Promise<{longitude,latitude,accuracy?}>` — 钉钉 JSAPI，否则现有逻辑
  - `scanQrCode()` — 已有函数内分支钉钉
  - `chooseImage(options): Promise<string[]>` — 返回本地 temp 路径数组，供现有 `uploadFile` 使用

- [ ] **Step 1: 实现 `jsapi.js` / `auth.js` / `chooseImage.js`**

`chooseImage` 对外：

```js
export function chooseImage({ count = 1, sourceType = ['camera', 'album'] } = {}) {
  if (isDingTalk()) {
    return dingTalkChooseImage({ count, sourceType })
  }
  return new Promise((resolve, reject) => {
    uni.chooseImage({
      count,
      sourceType,
      success: (res) => resolve(res.tempFilePaths || []),
      fail: reject
    })
  })
}
```

- [ ] **Step 2: 改 `scanCode.js`：钉钉优先 JSAPI，失败可再走原 H5 页（可选）；至少钉钉成功路径 + 非钉钉原逻辑**

- [ ] **Step 3: 改 `locationReporter.getLocationOnce`：钉钉走适配 `getLocation`**

- [ ] **Step 4: `scene.vue` / `park.vue` 将 `uni.chooseImage` 换成 `chooseImage`，上传逻辑不变**

- [ ] **Step 5: Commit**

```bash
git commit -m "feat(mobile): dingtalk jsapi location scan chooseImage adapters"
```

---

### Task 8: 登录编排 + 绑定页

**Files:**
- Create: `pages/login/bind.vue`
- Modify: `pages.json`、`pages/login/index.vue`
- Modify: `stores/user.js` 若需（一般复用 `setSession`）

**Interfaces:**
- 钉钉内进入登录页 `onShow`/`onLoad`：
  1. 若已有有效 token，走现有 guard（不重复免登）
  2. `ensureDingTalkReady()` → `requestDingTalkAuthCode()` → `dingtalkLogin`
  3. `code===200`：`setSession` + `resolveLoginTarget` 与现登录成功相同
  4. `code===40401`：`reLaunch` `/pages/login/bind`
  5. 其它错误：停留账号密码表单并 toast
- 非钉钉：不自动免登，只显示账号密码（可去掉演示账号预填或保留，与现网一致即可）
- 绑定页：用户名密码 → `dingtalkBind`（绑定前重新取一次 `authCode`，因一次性）→ 成功后同登录跳转

- [ ] **Step 1: 注册 `pages/login/bind`（放在 `pages` 列表靠前，非 tab）**

- [ ] **Step 2: 实现绑定页 UI（中文：标题「绑定系统账号」、说明「首次使用需绑定本系统账号」）**

- [ ] **Step 3: 改造登录页启动编排；免登进行中显示「钉钉登录中…」，可提供「使用账号密码登录」折叠/切换以免死等**

- [ ] **Step 4: 手工验收清单（开发者）**

  - 浏览器：账号密码仍可进三工作台  
  - 钉钉（或模拟）：40401 → 绑定页；绑定成功再进  

- [ ] **Step 5: Commit**

```bash
git commit -m "feat(mobile): dingtalk SSO flow and bind page"
```

---

### Task 9: 「我的」解绑 + 文档

**Files:**
- Modify: `pages/mine/index.vue`、`mobile-rescuer/README.md`、`mobile-rescuer/.env.example`、根 `README.md`（可选一小节钉钉说明）

**Interfaces:**
- `getMe()` 的 `dingtalkBound===true` 时显示「已绑定钉钉」+「解除钉钉绑定」按钮（确认框）→ `dingtalkUnbind` → toast → 刷新；**不**自动 logout
- README 补充：钉钉微应用配置项、所需环境变量、免登/绑定说明、JSAPI 权限、HTTPS 要求

- [ ] **Step 1: 我的页 UI + 解绑**

- [ ] **Step 2: 更新 README / .env.example**

```bash
# 后端
DINGTALK_ENABLED=true
DINGTALK_CORP_ID=
DINGTALK_APP_KEY=
DINGTALK_APP_SECRET=
DINGTALK_AGENT_ID=
```

- [ ] **Step 3: Commit**

```bash
git commit -m "docs: dingtalk H5 microapp setup and mobile unbind UI"
```

---

## 真机 / 钉钉联调（计划外但必做验收）

不单独占 Task 号，在 Task 8–9 完成后由实施者执行：

1. 开放平台创建 H5 微应用，首页指向部署的 H5 HTTPS 地址。  
2. 配置 JSAPI 权限与可信域名。  
3. 后端启用 `DINGTALK_*`。  
4. 对照 spec 验收标准 1–7 打勾。

---

## Self-Review（写作时已核对）

| Spec 要求 | 对应 Task |
|-----------|-----------|
| H5 微应用 / 方案 1 | 全局 + Task 6–8 |
| 免登优先 + 密码降级 | Task 4、8 |
| 首次账号绑定 | Task 4、8 |
| 定位/扫码/拍照 JSAPI | Task 7 |
| 浏览器兼容 | Task 7–8 |
| user 绑定字段 | Task 1–2 |
| jsapi-config | Task 3–4 |
| 移动端自解绑 | Task 4、9 |
| PC 管理员解绑 | Task 5 |
| enabled 开关 | Task 3–4 |
| 操作日志 | Task 4–5 |
| 验收标准 | Task 8 清单 + 联调节 |

无 TBD；未绑定码统一 `40401`；签名 URL 去 hash 与 spec 一致。
