# 钉钉派单工作通知设计

日期：2026-11-26  
状态：已确认（用户批准；由互动卡片改为工作通知，不创建卡片模板）

## 背景

调度员派车后，施救员只能在救援工作台里看到新任务。系统已有钉钉企业内部应用：免登、账号绑定（`user.dingtalk_userid`）、JSAPI 签名和 `agentId`。还没有把派单送到施救员钉钉里，也不能在钉钉里接单。

互动卡片能原地更新按钮，但必须先在钉钉卡片平台创建并发布模板。本方案改为企业工作通知，不创建卡片模板。

## 目标

调度员派车成功后，给该救援车绑定的施救员发一条钉钉工作通知。通知上有一个「接单」按钮。施救员点按钮后打开结果页，页面自动完成接单，派车记录变为已接单，不必打开救援工作台，也不必再点一次确认。

## 非目标

- 不创建钉钉卡片模板，不注册卡片回调，不使用机器人单聊互动卡片。
- 改派不发通知。
- 通知上没有退单按钮。
- 不发群消息或钉钉待办。
- 不改移动端现有页面。结果页由后端单独返回。
- 不在结果页提供工作台入口。

## 关键决策

| 决策点 | 结论 | 理由 |
|---|---|---|
| 触发 | 只在派车成功时 | 用户确认改派不通知 |
| 消息形态 | 工作通知 `action_card` | 不需要卡片模板；按钮可以带链接 |
| 接单时机 | 结果页拿到钉钉身份后自动调用现有 `accept` | 点通知按钮就是一次操作；GET 本身不接单，避免钉钉预取链接误接单 |
| 身份 | 用免登 `authCode` 核对点击人是被派施救员 | 只靠链接签名时，转发链接也能接单 |
| 失败 | 发通知失败不影响派车 | 用户确认派单仍成功 |

## 何时发通知

`DispatchOrderService.assign` 成功提交事务之后，为本次新插入的每条派车记录各发一条通知。新建工单时如果同时选了救援车，会走同一套派车，因此也会发通知。

以下情况不发通知，派车结果保持成功，并记录日志：

- `app.dingtalk.enabled` 为 false。
- 缺少 `corp-id`、`agent-id`、`app-key`、`app-secret` 或结果页公网根地址。
- 施救员没有绑定钉钉 userid。
- 调用钉钉工作通知接口失败。

改派（`AccidentVehicleClaimService.reassign`）不发通知。

## 通知内容

接口：`POST https://oapi.dingtalk.com/topapi/message/corpconversation/asyncsend_v2?access_token=...`

访问凭证复用现有 `DingTalkClient.getAccessToken()`。`agent_id` 使用已配置的 `app.dingtalk.agent-id`。`userid_list` 是该施救员的钉钉 userid。

消息类型为 `action_card`，一个按钮：

- 标题：`新的救援派单`
- 正文包含工单号、事故地点、救援车牌。地点为空时写「未填写地点」，车牌为空时写「未知车牌」。
- 按钮文字：`接单`
- 按钮链接：`{accept-base-url}/api/dingtalk/dispatch/accept?token={token}`

`accept-base-url` 是公网 HTTPS 根地址，不含末尾斜杠。

## 接单链接

token 不落库。格式为 `base64url(payload).base64url(hmac)`。

- payload 是 JSON：`assignmentId`、过期时间 `exp`（签发后 7 天，Unix 秒）。
- HMAC-SHA256 的密钥是 `app.dingtalk.app-secret`，消息是 payload 的 base64url 原文。
- 签名不匹配、payload 无法解析或已过期：结果页显示「链接已失效」，不接单。

不新增数据库字段。派车记录仍用现有主键。

## 结果页

`GET /api/dingtalk/dispatch/accept?token=...` 对匿名请求开放。它只返回 HTML，不修改派单。页面在钉钉内自动完成接单，用户不用再点按钮。

页面逻辑：

1. 没有 `dd` 或无法完成钉钉 JSAPI 鉴权时，显示「请在钉钉内打开」，不接单。
2. 调用现有 `GET /api/auth/dingtalk/jsapi-config`，用当前页完整 URL 完成 `dd.config`。
3. `dd.runtime.permission.requestAuthCode` 取得 `authCode`。
4. `POST /api/dingtalk/dispatch/accept`，body 为 `{ "token", "authCode" }`。
5. 按响应文案显示结果。

`POST /api/dingtalk/dispatch/accept` 同样对匿名请求开放。处理顺序：

1. 校验 token。无效或过期时返回「链接已失效」，不接单。
2. 用现有 `DingTalkClient.getUserIdByAuthCode` 换取点击人的钉钉 userid。
3. userid 必须等于该派车记录施救员的 `user.dingtalk_userid`。不是则返回「仅被派施救员可接单」，不改状态。
4. 状态为 `DISPATCHED` 时调用现有 `DispatchOrderService.accept(orderId, rescuerId)`，返回「已接单」。
5. 状态已是 `ACCEPTED` 且点击人是该施救员时，不重复接单，仍返回「已接单」。
6. 其他状态返回「当前不能接单」，不改状态。
7. `accept` 抛出的业务异常按「当前不能接单」返回。未预期异常记日志，也返回「当前不能接单」，不把派车改成失败以外的新状态。

POST 响应是 JSON：`{ "message": "已接单" }`，HTTP 200。链接无效也用 HTTP 200 和对应文案，避免结果页把业务拒绝显示成网络错误。`authCode` 为空时返回「请在钉钉内打开」。

## 配置

沿用 `app.dingtalk`，新增结果页根地址：

| 配置 | 作用 |
|---|---|
| `enabled` | 为 false 时不发通知 |
| `corp-id` | 结果页 JSAPI 鉴权 |
| `agent-id` | 工作通知的应用标识 |
| `app-key` / `app-secret` | access token，以及接单链接签名 |
| `accept-base-url` | 公网 HTTPS 根地址，用于拼接按钮链接 |

不新增卡片模板 ID、机器人编码、回调地址或回调密钥。

## 钉钉侧准备

- 使用现有企业内部应用，确认已开通工作通知。
- `accept-base-url` 的域名加入应用的 JSAPI 可信域名。否则结果页拿不到 `authCode`，不能接单。
- 服务器能访问 `oapi.dingtalk.com`。

## 测试

- 派车事务提交后，对已绑定施救员发送工作通知；钉钉关闭、未绑定或发送异常时派车仍成功。
- 一次派两辆车，提交后发两条通知；中途派车失败导致事务回滚时，一条都不发。
- 改派不发通知。
- GET 结果页不修改派车状态。
- token 被篡改或过期时不接单。
- POST 时 `authCode` 对应被派施救员且状态为 `DISPATCHED`，派车变为 `ACCEPTED`，文案为「已接单」。
- 同一施救员在已接单后再次 POST，状态不变，文案仍为「已接单」。
- 其他钉钉用户的 `authCode` 不改变派车状态。
- 派车已退单、中止或完成时，状态不变，文案为「当前不能接单」。
