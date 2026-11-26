# 钉钉派单互动卡片设计

日期：2026-11-26  
状态：已确认（用户批准）

## 背景

调度员派车后，施救员只能在救援工作台里看到新任务。系统已有钉钉企业内部应用：免登、账号绑定（`user.dingtalk_userid`）和 JSAPI。还没有把派单送到施救员钉钉里，也不能在钉钉里接单。

## 目标

调度员派车成功后，给该救援车绑定的施救员发一张钉钉机器人单聊互动卡片。施救员点「接单」后，这条派车记录立即变为已接单，不必打开工作台。

## 非目标

- 改派不发卡片，也不更新已发出的卡片。
- 卡片上没有退单按钮。
- 不发群卡片、工作通知文本或钉钉待办。
- 不使用 Stream 回调。
- 不改移动端页面，不在卡片里打开 H5。
- 不由代码创建卡片模板。模板在钉钉卡片平台手工搭建并发布。

## 关键决策

| 决策点 | 结论 | 理由 |
|---|---|---|
| 触发 | 只在派车成功时 | 用户确认改派不通知 |
| 投放场域 | 企业内部应用机器人单聊 `IM_ROBOT` | 卡片按钮才能回传并直接接单 |
| 接单 | 回调里调用现有 `DispatchOrderService.accept` | 与工作台接单同一套状态规则 |
| 失败 | 发卡或回调登记失败不影响派车 | 用户确认派单仍成功 |
| 回调接入 | HTTP，公网 HTTPS | 与现有 Spring Boot 服务一致；回调须在 2 秒内返回 |

## 何时发卡

`DispatchOrderService.assign` 成功提交事务之后，为本次新插入的每条派车记录各发一张卡片。新建工单时如果同时选了救援车，会走同一套派车，因此也会发卡。

以下情况不发卡，派车结果保持成功，并记录日志：

- `app.dingtalk.enabled` 为 false。
- 缺少企业 corpId、卡片模板 ID、机器人编码、回调 route key、回调 secret 或回调 URL。
- 施救员没有绑定钉钉 userid。
- 调用钉钉创建并投放卡片失败，或应用启动时注册回调地址失败。

改派（`AccidentVehicleClaimService.reassign`）不发卡。

## 卡片内容

模板变量全部为字符串：

| 变量 | 待接单 | 接单成功 | 不能接单 |
|---|---|---|---|
| `orderNo` | 工单号 | 不变 | 不变 |
| `accidentAddress` | 事故地点，空则显示「未填写地点」 | 不变 | 不变 |
| `vehiclePlate` | 救援车牌，空则显示「未知车牌」 | 不变 | 不变 |
| `status` | `pending` | `accepted` | `unavailable` |
| `statusText` | `待接单` | `已接单` | 见下方文案 |

模板约定：

- `status=pending` 时显示「接单」按钮。按钮点击类型为回传请求，回传参数 `action=accept`。
- `status` 为 `accepted` 或 `unavailable` 时隐藏「接单」按钮，展示 `statusText`。
- 可选展示点击人私有变量 `tip`。没有该变量时，拒绝他人点击只表现为卡片不变化。

## 投放

派车插入成功后，在同一事务内生成 `outTrackId`，格式为 `dispatch-` 加 UUID，写入 `dispatch_vehicle_assignment.dingtalk_out_track_id`。事务提交后再调用钉钉。

接口：`POST https://api.dingtalk.com/v1.0/card/instances/createAndDeliver`

- 访问凭证复用现有 `DingTalkClient.getAccessToken()`，放在请求头 `x-acs-dingtalk-access-token`。
- `cardTemplateId` 来自配置。
- `outTrackId` 使用上面写入的值。
- `callbackType` 为 `HTTP`，`callbackRouteKey` 来自配置。
- `openSpaceId` 为 `dtv1.card//IM_ROBOT.{dingtalkUserid}`。
- `imRobotOpenDeliverModel.spaceType` 为 `IM_ROBOT`，`robotCode` 来自配置。
- `userIdType` 为 `1`（userid）。
- `cardData.cardParamMap` 使用待接单变量。

发卡在事务提交之后执行。钉钉调用抛出的任何异常都只记日志，不回滚派车。一次派多辆车时，每条成功的派车记录各发一张。

## 回调

`POST /api/dingtalk/card/callback` 对匿名请求开放，不走 JWT。

### 签名

使用注册回调时的 `apiSecret` 校验请求头：

- `x-ddpaas-signature-timestamp`
- `x-ddpaas-signature`

签名算法为 HmacSHA256：密钥是 `apiSecret`，消息是时间戳的十进制字符串，结果做 Base64。时间戳与服务器时间相差超过 1 小时，或签名缺失、不匹配，返回 HTTP 401，不改派单，不返回卡片数据。

回调里的 `corpId` 必须等于已配置的 `app.dingtalk.corp-id`。不一致时按签名失败处理，返回 HTTP 401。

### 接单

签名和企业 ID 通过后，只有 `type=actionCallback` 才继续处理。其他类型返回 HTTP 200，响应体不包含 `cardData` 或 `userPrivateData`，派单和卡片都不变。

接单回调还要解析 `content`，且 `cardPrivateData.params.action=accept`。用 `outTrackId` 查找派车记录。

点击人的钉钉 userid 必须等于该派车记录施救员的 `user.dingtalk_userid`。

| 情况 | 派单 | 卡片响应 |
|---|---|---|
| 记录存在，点击人是该施救员，状态为 `DISPATCHED` | 调用现有 `accept(orderId, rescuerId)` | HTTP 200，`status=accepted`，`statusText=已接单` |
| 记录存在，点击人是该施救员，状态已是 `ACCEPTED` | 不重复接单 | HTTP 200，`status=accepted`，`statusText=已接单` |
| 记录存在，点击人是该施救员，状态不是 `DISPATCHED` 或 `ACCEPTED` | 不改状态 | HTTP 200，`status=unavailable`，`statusText=当前不能接单` |
| 点击人不是该施救员 | 不改状态 | HTTP 200，公共卡片数据不变；`userPrivateData.cardParamMap.tip=仅被派施救员可接单` |
| 找不到派车记录，或 action 不是 `accept` | 不改状态 | HTTP 200，`status=unavailable`，`statusText=卡片已失效` |
| `type` 不是 `actionCallback` | 不改状态 | HTTP 200，不返回卡片数据 |

成功和失效响应都带 `cardUpdateOptions.updateCardDataByKey=true`。他人点击只带 `updatePrivateDataByKey=true`，不改公共 `status`。回调处理中不调用钉钉的卡片更新接口。

`accept` 抛出的业务异常按「当前不能接单」返回。其他未预期异常记日志，返回 HTTP 200 和 `status=unavailable`、`statusText=当前不能接单`，避免钉钉因 5xx 反复重试把一次接单打乱。

## 数据

新增迁移，不改已有库的破坏性结构：

```sql
ALTER TABLE dispatch_vehicle_assignment
  ADD COLUMN dingtalk_out_track_id VARCHAR(64) DEFAULT NULL COMMENT '钉钉互动卡片 outTrackId',
  ADD UNIQUE KEY uk_dingtalk_out_track_id (dingtalk_out_track_id);
```

`DispatchVehicleAssignment` 增加该字段。插入语句和全行更新语句都带上它，避免后续 `update` 把已写入的值清掉。按 `dingtalk_out_track_id` 查询派车记录。

## 配置

沿用 `app.dingtalk`：

| 配置 | 作用 |
|---|---|
| `enabled` | 为 false 时不注册回调、不发卡 |
| `corp-id` | 校验回调来源企业 |
| `app-key` / `app-secret` | 获取 access token |
| `card-template-id` | 已发布的卡片模板 ID |
| `robot-code` | 机器人编码；留空时使用 `app-key` |
| `callback-route-key` | 回调路由键 |
| `callback-url` | 公网 HTTPS 回调地址，指向 `/api/dingtalk/card/callback` |
| `callback-secret` | 回调 `apiSecret` |

应用启动且钉钉启用、上述卡片配置齐全时，调用 `POST https://api.dingtalk.com/v1.0/card/callbacks/register`，`forceUpdate=true`。注册失败只记日志，不阻止应用启动。

## 钉钉侧准备

开放平台需要：

- 已发布的互动卡片模板，变量和按钮符合上文约定。
- 企业内部应用机器人。企业内部机器人的 `robotCode` 使用应用的 AppKey，除非开放平台给出单独编码。
- 应用权限「互动卡片实例写权限」。
- 服务器能访问 `api.dingtalk.com`，并且 `callback-url` 能从钉钉公网访问。

## 测试

- 派车事务提交后，对已绑定施救员调用发卡；钉钉关闭、未绑定或发卡异常时派车仍成功。
- 一次派两辆车，提交后发两张卡片；中途派车失败导致事务回滚时，一张都不发。
- 改派不发卡。
- 签名错误、过期时间戳、企业 ID 不匹配返回 401，不调用接单。
- 被派施救员在 `DISPATCHED` 时点击，派车变为 `ACCEPTED`，响应为已接单。
- 同一施救员在已接单后再次点击，状态不变，响应仍为已接单。
- 其他钉钉用户点击不改变派车状态。
- 派车已退单、中止或完成时点击，状态不变，响应为当前不能接单。
