# 事故车现场认领设计文档

## 概述

一单多事故车、多救援车时，当前系统无法表达「哪辆救援车负责哪辆事故车」，导致每辆救援车都能看到并操作全部事故车。本设计引入**到场认领**机制：由已到现场的施救员自行认领自己负责的事故车，系统保证一辆事故车同时只被一辆救援车认领。

## 背景与范围

### 现状问题

数据关系是隐式 N:M，中间没有任何绑定：

```
dispatch_order ──< dispatch_accident_vehicle      （事故车，N 辆）
      └──────────< dispatch_vehicle_assignment    （救援车/施救员，N 台）
```

两串子表只通过 `orderId` 关联，彼此之间没有约束，因此产生三个实际缺陷：

1. **全部可见**：`RescuerMobileService.getTask` 返回整单事故车，移动端 `task/detail.vue` 无条件渲染，2 辆车即为 2 条。
2. **默认误选**：`park.vue` 用 `applyVehicle(accidentVehicles.value[0])` 默认选中第一辆，两辆救援车会各自给同一辆车入库。
3. **跨人串写**：`saveScene` 执行 `sceneVehicleMapper.deleteByOrderId(orderId)`，A 车提交后 B 车一提交就删掉 A 的记录；`detainIn` 只校验「车牌属于本工单任一事故车」，B 车可替 A 车入库。

### 业务事实（已确认）

- **派单时无法预绑定**：调度员在派单时不知道哪辆救援车会对接哪辆事故车。
- **到场后现场安排**：配对信息只有施救员到达现场后才产生，由施救员自行认领。
- **独占**：一辆事故车同时只能归一辆救援车，先认领先得。
- **一辆救援车可认领多辆**：事故车多于救援车时必然发生。
- **必须签到后才能认领**：GPS 异常时走 `MANUAL` 签到（现有逻辑强制填写原因），因此不会阻断流程。
- **需要单车终态**：现场会有轻微受损、自行驶离、无需拖车的车辆；若不记录终态，工单永远无法完成。

### 本轮目标

1. 事故车增加「认领归属 + 处理终态」，认领原子且独占
2. 施救员端区分「我负责的 / 待认领 / 他人已处理」
3. 现场采集、入库、受损照片的写操作按认领范围收紧
4. 工单完成增加「所有事故车已终态」前置条件
5. 调度员可强制改派或释放，作为现场纠错通道

### 明确不做

- 多车合力处理同一辆事故车（已确认为独占模型）
- 派单时预绑定、自动配对算法
- 工单拆分 / 子工单模型
- 实时轨迹、到达时间预测
- 报表新增「单车处理量」指标（后续迭代）

## 业务决策

| 决策点 | 结论 | 理由 |
|--------|------|------|
| 认领独占性 | 独占，条件更新抢占 | 符合「一车一拖」物理约束；无需关联表 |
| 认领时机 | 必须已签到 | 贴合「到场才安排」；`MANUAL` 签到已提供定位异常兜底 |
| 事故车终态 | 需要（待认领/处理中/已拖离/自行驶离） | 否则「无需拖车」场景会死锁工单完成 |
| 调度员改派 | 不受签到限制 | 调度员是纠错通道，本就远程操作 |
| 释放时机 | 退单与中止都自动释放，回池后可再派 | 退单后无人负责必须回池；工单中止后所有活跃认领一并回池，便于统计与后续复用，中止原因由 `abort_reason` 留痕 |

## 数据模型

仅修改一张表，新增四列：

```sql
ALTER TABLE `dispatch_accident_vehicle`
  ADD COLUMN `handle_assignment_id` BIGINT DEFAULT NULL COMMENT '认领该车的派车记录 dispatch_vehicle_assignment.id',
  ADD COLUMN `handle_status` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/HANDLING/DONE/SELF_LEFT',
  ADD COLUMN `claimed_at` DATETIME DEFAULT NULL COMMENT '认领时刻（签到后，约等于到场时刻）',
  ADD COLUMN `handle_remark` VARCHAR(200) DEFAULT NULL COMMENT '免拖原因或调度员改派说明（仅保留最近一次）',
  ADD KEY `idx_order_handle` (`dispatch_order_id`, `handle_status`),
  ADD KEY `idx_handle_assignment` (`handle_assignment_id`);
```

- **不建唯一索引**：一辆救援车可认领多辆事故车，独占性由条件更新保证
- **不加新表**：不引入 `dispatch_assignment_vehicle` 关联表
- `handle_assignment_id` 不加外键约束，与现有表（`dispatch_scene_vehicle.assignment_id`、`dispatch_media.assignment_id`）保持一致，避免与既有删除逻辑冲突

### 状态机

```
PENDING ──claim──> HANDLING ──detainIn / 标记已拖离──> DONE
   │                  │
   │                  └──selfLeft──> SELF_LEFT
   └──调度员标记免拖──────────────────> SELF_LEFT

HANDLING ──release（施救员主动 / 退单 / 调度员强制）──> PENDING
```

约束：

- `DONE` / `SELF_LEFT` 为终态，不可回退；调度员可强制改派归属，但状态保持终态
- `SELF_LEFT` 必须填写原因，写入 `handle_remark`
- **施救员只能在已认领（`HANDLING`）时操作**，包括标记免拖；`PENDING` 直接转 `SELF_LEFT` 仅限调度员在 PC 端操作
- 释放仅在 `HANDLING` 且无业务数据时允许（见「释放规则」）

因此新增四列：`handle_assignment_id`、`handle_status`、`claimed_at`、`handle_remark`。

## 接口设计

### 移动端（施救员）

前缀 `/api/mobile/rescuer`，沿用现有 `RescuerMobileController`。

| Method | Path | 权限 | 说明 |
|--------|------|------|------|
| POST | `/tasks/{orderId}/accident-vehicles/{avId}/claim` | `rescuer:claim` | 认领；要求已签到 |
| POST | `/tasks/{orderId}/accident-vehicles/{avId}/release` | `rescuer:claim` | 主动释放，仅限无业务数据 |
| POST | `/tasks/{orderId}/accident-vehicles/{avId}/done` | `rescuer:scene` | 手动标记已拖离（无入库场景） |
| POST | `/tasks/{orderId}/accident-vehicles/{avId}/self-left` | `rescuer:scene` | 标记自行驶离免拖，body `{remark}` 必填 |

### PC 端（调度员）

前缀 `/api/dispatch`，沿用现有 `DispatchController`。

| Method | Path | 权限 | 说明 |
|--------|------|------|------|
| POST | `/{orderId}/accident-vehicles/{avId}/reassign` | `dispatch:dispatch` | 强制改派给指定派车，body `{assignmentId}`，不受签到限制 |
| POST | `/{orderId}/accident-vehicles/{avId}/release` | `dispatch:dispatch` | 强制释放回待认领池，不受业务数据限制 |
| POST | `/{orderId}/accident-vehicles/{avId}/self-left` | `dispatch:edit` | 调度员标记免拖，body `{remark}` 必填 |

### 权限增量

新增 BUTTON 权限 `rescuer:claim`（挂 `mobile:rescuer` 模块下），授予 `TOW_DRIVER` 与 `ADMIN`。其余复用已有 `rescuer:scene` / `rescuer:park` / `dispatch:dispatch` / `dispatch:edit`。

### 响应字段

`accidentVehicles` 每项新增：

```json
{
  "id": 12,
  "plateNo": "浙F765531",
  "handleStatus": "PENDING",
  "handleAssignmentId": null,
  "handleRescuerName": null,
  "handleVehiclePlate": null,
  "claimedAt": null,
  "handleRemark": null
}
```

由 `AccidentVehicleClaimService.decorate(orderId, rows)` 统一填充认领字段，PC 的 `enrich` 与移动端的 `getTask` 共用同一方法，避免各自推导归属。

**不新建 VO**：直接在 `DispatchAccidentVehicle` 实体上增加四个表字段 + 两个只读展示字段（`handleRescuerName`、`handleVehiclePlate`），与现有 `DispatchOrder` 的 enrich 风格一致。

## 并发与校验

### 认领（原子抢占）

禁止「先查再写」，使用条件更新拿受影响行数：

```sql
UPDATE dispatch_accident_vehicle
   SET handle_assignment_id = #{assignmentId},
       handle_status        = 'HANDLING',
       claimed_at           = NOW()
 WHERE id = #{accidentVehicleId}
   AND dispatch_order_id  = #{orderId}
   AND handle_status      = 'PENDING'
   AND handle_assignment_id IS NULL
```

- `rows == 0`：回查该车当前归属，返回「该事故车已被 粤B·救援02 认领」；若为终态则返回「该事故车已完成处理」
- 前置校验顺序：工单存在 → 当前用户有该工单的派车记录 → `assignment.checkedInAt != null`（否则「请先签到」）→ 派车状态非 `REJECTED`/`ABORTED`/`COMPLETED`
- 同一派车重复认领同一辆车视为幂等成功（`handle_assignment_id` 已等于自己）

### 写操作收紧

| 操作 | 现状校验 | 调整为 |
|------|----------|--------|
| `saveScene` | 车牌属于本工单任一事故车 | 提交的每辆车必须 `handle_assignment_id = 我的派车` |
| `detainIn` | 车牌属于本工单任一事故车 | 车牌对应的车必须由我认领 |
| `addMedia(DAMAGE)` | `requireOrderAccidentVehicle` | 必须是本派车认领的事故车 |
| `listMedia` / `getTask` | 整单可见 | 保持整单可见（只读展示需要），写操作才收紧 |

### 释放规则

| 触发 | 范围 | 结果 |
|------|------|------|
| 施救员主动释放 | 仅当无入库记录、无现场采集行、无受损照片 | `HANDLING` → `PENDING`，清空 `handle_assignment_id`/`claimed_at` |
| 施救员退单 `reject` | 该派车名下全部认领 | 自动释放回 `PENDING` |
| `refreshOrderStatus` 判定派车失效（全部 REJECTED/ABORTED） | 该派车名下全部认领 | 自动释放 |
| 工单中止 `abort` | 该单每个活跃派车名下的全部认领 | 全部回 `PENDING`（订单已终止，回池便于统计与后续复用；中止原因由 `abort_reason` 留痕） |
| 调度员强制释放 | 无视业务数据限制 | 回 `PENDING`，保留 `handle_remark` 说明 |

### 完成条件

**PC `DispatchOrderService.complete(orderId)`**，在现有「无活跃派车 + 至少一个已完成」基础上追加：

```
所有事故车的 handle_status ∈ {DONE, SELF_LEFT}
```

否则抛「还有 N 辆事故车未处理：浙F12345、浙F00001」。工单状态为 `ABORTED` 时不校验。

**移动端 `complete(orderId, rescuerId)`**：追加「我认领的事故车全部终态」，否则抛「我负责的事故车还有 N 辆未处理」。若该派车一辆都未认领，则允许本人完成（不虚构硬性要求），整单仍受 PC 端完成校验约束。

**自动置终态**：`detainIn` 成功后，将对应事故车由 `HANDLING` → `DONE`（同一事务内）。

### 不可避免的边界

- 事故车数量为 0 的工单（历史数据存在，如 `RO202610260001`）：跳过终态校验，保持现有行为
- 事故车全部 `SELF_LEFT`：允许完成，`detained_vehicle` 无记录属正常

## 移动端交互

### `pages/task/detail.vue`

现在：

```js
if (o.accidentVehicles?.length) return o.accidentVehicles
```

改为三段分组渲染：

1. **我负责的**（`handleAssignmentId === 我的派车 id`）：显示车牌/车型/当事人 + 状态徽标；可进入现场采集、入库、拍照
2. **待认领**（`handleStatus === 'PENDING'`）：每行右侧「认领」按钮；未签到则禁用并提示「请先签到」；点击后 `uni.showModal` 确认（避免现场误触抢占）
3. **其他**（`HANDLING` 且非我 / `DONE` / `SELF_LEFT`）：只读，展示认领人车牌与状态

我的派车 id 来源：`RescuerTaskDetail.order.rescuerId` 不足以判定，需在 `getTask` 响应的 `assignedVehicle` 旁增加 `assignmentId` 字段（`AssignedVehicleSnapshot` 或 `RescuerTaskDetail` 直接新增）。

### `pages/task/scene.vue`

无需改逻辑：其数据源 `order.accidentVehicles` 在认领后仍需全量返回（用于展示他人车辆），因此改为显式过滤：

```js
const mine = accidentVehicles.filter(v => v.handleAssignmentId === assignmentId)
```

初始化采集行时用 `mine`，空则提示「请先认领事故车」。

### `pages/task/park.vue`

`applyVehicle(accidentVehicles.value[0])` 改为 `applyVehicle(mine[0])`，选择器列表也收敛到 `mine`。

### `pages/task/list.vue`

保持不变（YAGNI）。列表中可在副标题显示 `已处理 1/2` 作为增强项，本轮不做。

## PC 端交互

`DispatchDetail.vue` 的「已派车辆」区域改为认领看板，每辆事故车一行：

| 车牌 | 车型 | 状态 | 认领车辆/施救员 | 操作 |
|------|------|------|-----------------|------|
| 浙F765531 | 面包车 | 处理中 | 粤B·救援03 / 停车场演示 | 改派 / 释放 |
| 浙F666551 | 轿车 | 待认领 | — | 指定车辆 |

- 「待认领」可直接指定某台已派车辆（走 `reassign`）；调度员也可对其「免拖」（`PENDING` → `SELF_LEFT`，原因写入 `handle_remark`）
- 「处理中」可强制改派或释放；「已拖离/自行驶离」只读，后端会直接拒绝
- 顶部汇总：`已处理 1/2`
- 中止按钮点击时若有未终态事故车，弹二次确认提示「仍有 N 辆事故车未处理，确认中止？」

## 迁移

增量脚本 `database/migrate_2026-10-28_accident_vehicle_claim.sql`：

1. 加四列与两个索引，逐项用 `information_schema` 判断存在性（与 `migrate_2026-10-27_scene_multi_vehicle.sql` 的 `PREPARE stmt` 风格一致）
2. 回填历史数据。

> 下面两段 SQL 为语义示意；实际发布的脚本里「进行中且仅 1 辆事故车」那一段改用派生表 JOIN，因为 MySQL 不允许在 `UPDATE` 目标表的同时于子查询中 `SELECT` 同表（ERROR 1093）。语义与原相关子查询 `COUNT(*) = 1` 一致。

```sql
-- 已完成工单：事故车视为已拖离
UPDATE dispatch_accident_vehicle a
  JOIN dispatch_order o ON o.id = a.dispatch_order_id
   SET a.handle_status = 'DONE'
 WHERE o.status = 'COMPLETED';

-- 进行中且仅 1 辆事故车的工单：绑定到最早的有效派车，避免演示中断
UPDATE dispatch_accident_vehicle a
  JOIN dispatch_order o ON o.id = a.dispatch_order_id
  JOIN (SELECT dispatch_order_id, MIN(id) AS aid
          FROM dispatch_vehicle_assignment
         WHERE status IN ('DISPATCHED','ACCEPTED')
         GROUP BY dispatch_order_id) x ON x.dispatch_order_id = o.id
   SET a.handle_assignment_id = x.aid,
       a.handle_status = 'HANDLING',
       a.claimed_at = NOW()
 WHERE o.status IN ('DISPATCHED','ACCEPTED')
   AND (SELECT COUNT(*) FROM dispatch_accident_vehicle b
         WHERE b.dispatch_order_id = a.dispatch_order_id) = 1;
```

3. `SELF_LEFT` 不回填：无历史依据，保持 `PENDING` 不影响 `ABORTED` 工单（不参与完成校验）
4. 权限：插入 `rescuer:claim` 并授权 `TOW_DRIVER`、`ADMIN`

`database/init.sql` 需同步更新表结构与权限种子，保证新环境一致。

## 后端改动清单

| 文件 | 改动 |
|------|------|
| `entity/DispatchAccidentVehicle.java` | 新增 4 个表字段 + 2 个只读展示字段（`handleRescuerName`、`handleVehiclePlate`） |
| `mapper/DispatchAccidentVehicleMapper.java` | 新增 `claimIfFree`、`release`、`updateHandleStatus`、`findById`、`countByAssignmentId` |
| `mapper/DispatchSceneVehicleMapper.java` | 新增 `deleteByOrderAndAccidentVehicleIds`，`saveScene` 改用此方法 |
| `dto/SelfLeftRequest.java` | 新建，`remark` 非空校验 |
| `service/AccidentVehicleClaimService.java` | 新建：claim / release / done / selfLeft / reassign / decorate / requireClaimedBy / requireAllHandled |
| `service/RescuerMobileService.java` | `saveScene`/`detainIn`/`addMedia` 改用认领校验；`getTask` 填充认领字段与 `assignmentId` |
| `service/DispatchOrderService.java` | `reject`/`refreshOrderStatus` 释放认领；`complete` 增加终态前置；`enrich` 填充认领信息 |
| `controller/RescuerMobileController.java` | 新增 4 个端点 |
| `controller/DispatchController.java` | 新增 3 个端点 |

### 建议的类边界

认领逻辑集中在 `AccidentVehicleClaimService`，其余 service 通过依赖它做校验，避免认领规则散落在 3 个 service 里。职责：

- `claim(orderId, avId, assignmentId)` / `release(...)` / `markDone(...)` / `markSelfLeft(...)`
- `requireClaimedBy(avId, assignmentId)`：供 `saveScene`/`detainIn`/`addMedia` 复用
- `requireAllHandled(orderId)`：供完成校验复用

## 测试策略

### 后端单测（Mockito，沿用现有风格）

`AccidentVehicleClaimServiceTest`：

1. 认领成功：条件更新返回 1 → 状态 `HANDLING`
2. 并发失败：条件更新返回 0 且归属他人 → 抛出含车牌与认领人的提示
3. 未签到认领 → 「请先签到」
4. 派车已退单认领 → 拒绝
5. 重复认领同一辆（归属为自己）→ 幂等成功，不再更新
6. 已终态认领 → 拒绝

`RescuerMobileServiceTest` 增补：

7. `saveScene` 提交未认领的车 → 拒绝
8. `saveScene` 只按提交车辆的 id 删除（验证 `deleteByOrderAndAccidentVehicleIds` 参数）
9. `detainIn` 车牌属于他人认领 → 拒绝
10. `addMedia(DAMAGE)` 关联他人事故车 → 拒绝
11. `detainIn` 成功后事故车变 `DONE`

`DispatchOrderServiceTest` 增补：

12. `complete` 存在 `PENDING` 事故车 → 抛「还有 N 辆事故车未处理」
13. 事故车全部 `DONE`/`SELF_LEFT` → 允许完成
14. 无事故车工单 → 允许完成（回归）
15. `reject` 释放该派车全部认领

### 前端验证

前端无测试框架，采用真实接口 + 渲染后 DOM 断言（同上一轮做法）：

1. 两辆事故车、两台救援车的工单，A 车签到后认领 1 号车 → `detail` 页显示「我负责的」1 条、「待认领」1 条
2. B 车同时认领 1 号车 → 报错「已被认领」，列表仍为他人已处理
3. B 车认领 2 号车后，其 `scene` 页仅出现 1 辆
4. A 车入库后被认领车变「已拖离」，B 车未处理时 PC 点完成 → 被拦截
5. 两车都终态 → 完成成功，`detain` 记录与事故车一一对应

### SQL 级验证

在真实库执行：

```sql
SELECT id, plate_no, handle_status, handle_assignment_id, claimed_at
  FROM dispatch_accident_vehicle WHERE dispatch_order_id = 19;
```

确认认领后仅供需一致，且并发压测时只有一行被更新。

## 交付物

- `database/migrate_2026-10-28_accident_vehicle_claim.sql`（含回填与权限）
- `database/init.sql` 同步表结构与权限种子
- 后端：实体/Mapper/Service/Controller/DTO + 单测（上述 1–15）
- 移动端：`detail.vue` 三段式认领 UI、`scene.vue`/`park.vue` 数据源收敛
- PC 端：`DispatchDetail.vue` 认领看板 + 完成拦截提示
- 本设计文档

## 风险与回滚

| 风险 | 缓解 |
|------|------|
| 认领后施救员手机丢失/换人，车辆被锁死 | 调度员强制改派/释放；退单自动释放 |
| 现场无信号导致签到失败进而无法认领 | 已有 `MANUAL` 签到 + 填原因兜底 |
| 历史工单因新增完成校验无法收尾 | 迁移脚本回填 `COMPLETED` → `DONE`；`ABORTED` 不校验 |
| 强制改派造成现场重复作业 | 改派时记录 `handle_remark`，PC 看板可见历次归属变更 |

回滚：新增列均带默认值，旧代码不读取即可正常运行；撤回 API 端点与前端改动后，`handle_status` 列留作无用途字段，不影响既有查询（均为 `SELECT *` 投影到未使用属性）。
