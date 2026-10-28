# 事故车现场认领实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 让一单多事故车、多救援车时，施救员签到后各自认领自己负责的事故车，系统保证一辆事故车同时只归一辆救援车，并记录每辆车的处理终态。

**Architecture:** 在 `dispatch_accident_vehicle` 上新增认领归属列（`handle_assignment_id`）与终态列（`handle_status`），用条件更新实现原子抢占；认领规则集中在新服务 `AccidentVehicleClaimService`，现场采集 / 入库 / 拍照的写操作改为按认领校验，工单完成增加「所有事故车已终态」前置。

**Tech Stack:** Java 17 + Spring Boot 3.2 + MyBatis 注解 Mapper + MySQL 8.4 + Vue 3 + uni-app（H5）

## Global Constraints

- 数据库：MySQL 8.4，库名 `vue_springboot_system`，字符集 `utf8mb4` / `utf8mb4_unicode_ci`
- MyBatis：`map-underscore-to-camel-case: true`（已启用），实体驼峰字段可直接映射下划线列
- Mapper 风格：全部使用注解 SQL（`@Select` / `@Insert` / `@Update` / `@Delete`），不新增 XML
- 后端测试：JUnit 5 + Mockito（`@ExtendWith(MockitoExtension.class)`），同包路径 `backend/src/test/java/com/example/backend/service`
- 统一响应：`Result.success(data)` / `Result.error(message)`；业务异常用 `RuntimeException`，Controller 内 `try/catch` 转 `Result.error`
- 中文提示语：面向用户，形如「请先签到」「该事故车已被 粤B·救援02 认领：浙F765531」
- 事故车终态常量：`PENDING` / `HANDLING` / `DONE` / `SELF_LEFT`
- 迁移脚本命名：`database/migrate_2026-10-28_accident_vehicle_claim.sql`；脚本必须可重复执行（用 `information_schema` 判断）
- 权限：新增 `rescuer:claim`，id = 77，父权限 53（`mobile:rescuer`），授予角色 `TOW_DRIVER`(3) 与 `ADMIN`(5)
- 前端 PC：不改 `enterprise.css`，沿用 `.data-table` / `.panel` / `.badge` 现有类
- 移动端：`uni-app` Vue3 组合式 API，接口统一走 `mobile-rescuer/src/api/rescuer.js`
- 不加外键约束（与现有表一致）

---

## 文件结构

| 文件 | 责任 |
|------|------|
| `database/migrate_2026-10-28_accident_vehicle_claim.sql` | 建列、建索引、回填历史、授权 |
| `database/init.sql` | 同步表结构与权限种子（新环境一致性） |
| `backend/.../entity/DispatchAccidentVehicle.java` | 4 个表字段 + 2 个只读展示字段 |
| `backend/.../mapper/DispatchAccidentVehicleMapper.java` | 认领条件更新、释放、强制改派、状态更新 |
| `backend/.../mapper/DispatchSceneVehicleMapper.java` | 按事故车 id 集合删除、按车统计 |
| `backend/.../mapper/DispatchMediaMapper.java` | 按事故车统计受损照片 |
| `backend/.../service/AccidentVehicleClaimService.java` | **唯一**认领规则来源：claim/release/markDone/markSelfLeft/reassign/decorate/校验 |
| `backend/.../service/RescuerMobileService.java` | 写操作改为认领校验；`getTask` 返回 `assignmentId` |
| `backend/.../service/DispatchOrderService.java` | 完成前置、退单释放、`enrich` 填认领信息 |
| `backend/.../dto/SelfLeftRequest.java` | 免拖原因请求体 |
| `backend/.../dto/RescuerTaskDetail.java` | 新增 `assignmentId` |
| `backend/.../controller/RescuerMobileController.java` | 移动端 4 个认领端点 |
| `backend/.../controller/DispatchController.java` | PC 端 3 个纠错端点 |
| `mobile-rescuer/src/api/rescuer.js` | 认领相关请求函数 |
| `mobile-rescuer/src/pages/task/detail.vue` | 三段式认领 UI |
| `mobile-rescuer/src/pages/task/scene.vue` | 采集数据源收敛到我认领的车 |
| `mobile-rescuer/src/pages/task/park.vue` | 入库默认车辆收敛到我认领的车 |
| `frontend/src/api/dispatch.js` | 改派 / 强制释放请求函数 |
| `frontend/src/views/dispatch/DispatchDetail.vue` | 认领看板 + 中止二次确认 |

---

## Task 1: 数据库迁移与权限

**Files:**
- Create: `database/migrate_2026-10-28_accident_vehicle_claim.sql`
- Modify: `database/init.sql`

**Interfaces:**
- Produces: 表 `dispatch_accident_vehicle` 新增列 `handle_assignment_id BIGINT NULL`、`handle_status VARCHAR(16) NOT NULL DEFAULT 'PENDING'`、`claimed_at DATETIME NULL`、`handle_remark VARCHAR(200) NULL`；索引 `idx_order_handle`、`idx_handle_assignment`；权限码 `rescuer:claim`

- [ ] **Step 1: 编写迁移脚本**

Create `database/migrate_2026-10-28_accident_vehicle_claim.sql`:

```sql
-- 事故车现场认领：认领归属 + 单车终态（2026-10-28）
USE vue_springboot_system;

SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_accident_vehicle'
    AND COLUMN_NAME = 'handle_assignment_id');
SET @ddl = IF(@c = 0,
  'ALTER TABLE `dispatch_accident_vehicle` ADD COLUMN `handle_assignment_id` BIGINT DEFAULT NULL COMMENT ''认领该车的派车记录 dispatch_vehicle_assignment.id'' AFTER `sort_order`',
  'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_accident_vehicle'
    AND COLUMN_NAME = 'handle_status');
SET @ddl = IF(@c = 0,
  'ALTER TABLE `dispatch_accident_vehicle` ADD COLUMN `handle_status` VARCHAR(16) NOT NULL DEFAULT ''PENDING'' COMMENT ''PENDING/HANDLING/DONE/SELF_LEFT'' AFTER `handle_assignment_id`',
  'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_accident_vehicle'
    AND COLUMN_NAME = 'claimed_at');
SET @ddl = IF(@c = 0,
  'ALTER TABLE `dispatch_accident_vehicle` ADD COLUMN `claimed_at` DATETIME DEFAULT NULL COMMENT ''认领时刻'' AFTER `handle_status`',
  'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @c = (SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_accident_vehicle'
    AND COLUMN_NAME = 'handle_remark');
SET @ddl = IF(@c = 0,
  'ALTER TABLE `dispatch_accident_vehicle` ADD COLUMN `handle_remark` VARCHAR(200) DEFAULT NULL COMMENT ''免拖原因或改派说明'' AFTER `claimed_at`',
  'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @c = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_accident_vehicle'
    AND INDEX_NAME = 'idx_order_handle');
SET @ddl = IF(@c = 0,
  'ALTER TABLE `dispatch_accident_vehicle` ADD KEY `idx_order_handle` (`dispatch_order_id`, `handle_status`)',
  'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @c = (SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'dispatch_accident_vehicle'
    AND INDEX_NAME = 'idx_handle_assignment');
SET @ddl = IF(@c = 0,
  'ALTER TABLE `dispatch_accident_vehicle` ADD KEY `idx_handle_assignment` (`handle_assignment_id`)',
  'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

-- 回填：已完成工单的事故车视为已拖离
UPDATE `dispatch_accident_vehicle` a
  JOIN `dispatch_order` o ON o.id = a.dispatch_order_id
   SET a.handle_status = 'DONE'
 WHERE o.status = 'COMPLETED'
   AND a.handle_status = 'PENDING';

-- 回填：进行中且只有 1 辆事故车的工单，绑定到最早的有效派车
UPDATE `dispatch_accident_vehicle` a
  JOIN `dispatch_order` o ON o.id = a.dispatch_order_id
  JOIN (SELECT dispatch_order_id, MIN(id) AS aid
          FROM `dispatch_vehicle_assignment`
         WHERE status IN ('DISPATCHED','ACCEPTED')
         GROUP BY dispatch_order_id) x ON x.dispatch_order_id = o.id
   SET a.handle_assignment_id = x.aid,
       a.handle_status = 'HANDLING',
       a.claimed_at = NOW()
 WHERE o.status IN ('DISPATCHED','ACCEPTED')
   AND a.handle_status = 'PENDING'
   AND a.handle_assignment_id IS NULL
   AND (SELECT COUNT(*) FROM `dispatch_accident_vehicle` b
         WHERE b.dispatch_order_id = a.dispatch_order_id) = 1;

-- 权限：事故车认领
INSERT IGNORE INTO `permission`
  (`id`, `permission_name`, `permission_code`, `permission_type`, `parent_id`, `sort_order`)
VALUES (77, '事故车认领', 'rescuer:claim', 'BUTTON', 53, 10);

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, 77 FROM `role` r
 WHERE r.role_code IN ('TOW_DRIVER','ADMIN')
   AND NOT EXISTS (SELECT 1 FROM `role_permission` rp
                    WHERE rp.role_id = r.id AND rp.permission_id = 77);
```

- [ ] **Step 2: 同步 init.sql**

在 `database/init.sql` 中 `CREATE TABLE \`dispatch_accident_vehicle\`` 的 `sort_order` 之后插入四列：

```sql
  `handle_assignment_id` BIGINT DEFAULT NULL COMMENT '认领该车的派车记录 dispatch_vehicle_assignment.id',
  `handle_status` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/HANDLING/DONE/SELF_LEFT',
  `claimed_at` DATETIME DEFAULT NULL COMMENT '认领时刻',
  `handle_remark` VARCHAR(200) DEFAULT NULL COMMENT '免拖原因或改派说明',
```

并在该表 `KEY \`idx_plate_no\` (\`plate_no\`)` 后补：

```sql
  KEY `idx_order_handle` (`dispatch_order_id`, `handle_status`),
  KEY `idx_handle_assignment` (`handle_assignment_id`),
```

同时把权限种子补到 `init.sql` 的 `permission` INSERT 中（若为逐条 INSERT，追加同样一行）：

```sql
(77, '事故车认领', 'rescuer:claim', 'BUTTON', 53, 10),
```

- [ ] **Step 3: 在本地库执行迁移**

Run:

```powershell
$env:MYSQL_PWD="minth@888"; & "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -h 127.0.0.1 -P 3306 < d:\cursorworkspace\database\migrate_2026-10-28_accident_vehicle_claim.sql
```

Expected: 无报错输出。

- [ ] **Step 4: 验证列与回填结果**

Run:

```powershell
$env:MYSQL_PWD="minth@888"; & "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -h 127.0.0.1 -P 3306 -t -e "SELECT COLUMN_NAME, COLUMN_TYPE, IS_NULLABLE, COLUMN_DEFAULT FROM information_schema.COLUMNS WHERE TABLE_SCHEMA='vue_springboot_system' AND TABLE_NAME='dispatch_accident_vehicle' AND COLUMN_NAME IN ('handle_assignment_id','handle_status','claimed_at','handle_remark') ORDER BY ORDINAL_POSITION;"
```

Expected: 输出包含 `handle_assignment_id` / `handle_status` / `claimed_at` / `handle_remark` 四行。

Run:

```powershell
$env:MYSQL_PWD="minth@888"; & "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -h 127.0.0.1 -P 3306 -t -e "SELECT handle_status, COUNT(*) c FROM vue_springboot_system.dispatch_accident_vehicle GROUP BY handle_status;"
```

Expected: 至少出现 `DONE` 与 `PENDING` 两个分组（历史数据中既有已完成工单也有进行中工单）。

- [ ] **Step 5: 提交**

```bash
git add database/migrate_2026-10-28_accident_vehicle_claim.sql database/init.sql
git commit -m "feat(db): 事故车认领字段与权限 rescuer:claim"
```

---

## Task 2: 实体与 Mapper 扩展

**Files:**
- Modify: `backend/src/main/java/com/example/backend/entity/DispatchAccidentVehicle.java`
- Modify: `backend/src/main/java/com/example/backend/mapper/DispatchAccidentVehicleMapper.java`
- Modify: `backend/src/main/java/com/example/backend/mapper/DispatchSceneVehicleMapper.java`
- Modify: `backend/src/main/java/com/example/backend/mapper/DispatchMediaMapper.java`

**Interfaces:**
- Produces:
  - `DispatchAccidentVehicle` 字段：`Long handleAssignmentId`、`String handleStatus`、`LocalDateTime claimedAt`、`String handleRemark`、`String handleRescuerName`、`String handleVehiclePlate`
  - `DispatchAccidentVehicleMapper.findById(Long id): DispatchAccidentVehicle`
  - `DispatchAccidentVehicleMapper.claimIfFree(Long orderId, Long accidentVehicleId, Long assignmentId): int`
  - `DispatchAccidentVehicleMapper.release(Long id, Long assignmentId): int`
  - `DispatchAccidentVehicleMapper.releaseAllByAssignment(Long orderId, Long assignmentId): int`
  - `DispatchAccidentVehicleMapper.forceAssign(Long orderId, Long id, Long assignmentId): int`
  - `DispatchAccidentVehicleMapper.forceRelease(Long orderId, Long id, String remark): int`
  - `DispatchAccidentVehicleMapper.updateHandleStatus(Long id, String status, String remark): int`
  - `DispatchSceneVehicleMapper.deleteByOrderAndAccidentVehicleIds(Long orderId, List<Long> accidentVehicleIds): int`
  - `DispatchSceneVehicleMapper.countByOrderAndAccidentVehicle(Long orderId, Long accidentVehicleId): int`
  - `DispatchMediaMapper.countDamageByOrderAndAccidentVehicle(Long orderId, Long accidentVehicleId): int`

- [ ] **Step 1: 扩展实体**

Replace `backend/src/main/java/com/example/backend/entity/DispatchAccidentVehicle.java` body:

```java
package com.example.backend.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DispatchAccidentVehicle {
    private Long id;
    private Long dispatchOrderId;
    private Integer sortOrder;
    private Long handleAssignmentId;
    private String handleStatus;
    private LocalDateTime claimedAt;
    private String handleRemark;
    private String plateNo;
    private Long vehicleTypeId;
    private String vehicleTypeName;
    private String partyName;
    private String partyPhone;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    /** Non-table display fields */
    private String handleRescuerName;
    private String handleVehiclePlate;
}
```

- [ ] **Step 2: 扩展事故车 Mapper**

Replace `backend/src/main/java/com/example/backend/mapper/DispatchAccidentVehicleMapper.java` body:

```java
package com.example.backend.mapper;

import com.example.backend.entity.DispatchAccidentVehicle;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DispatchAccidentVehicleMapper {

    @Select("SELECT * FROM dispatch_accident_vehicle WHERE dispatch_order_id = #{orderId} ORDER BY sort_order, id")
    List<DispatchAccidentVehicle> findByOrderId(Long orderId);

    @Select("SELECT * FROM dispatch_accident_vehicle WHERE id = #{id}")
    DispatchAccidentVehicle findById(Long id);

    @Delete("DELETE FROM dispatch_accident_vehicle WHERE dispatch_order_id = #{orderId}")
    int deleteByOrderId(Long orderId);

    @Insert("INSERT INTO dispatch_accident_vehicle (dispatch_order_id, sort_order, plate_no, vehicle_type_id, " +
            "vehicle_type_name, party_name, party_phone) VALUES (#{dispatchOrderId}, #{sortOrder}, #{plateNo}, " +
            "#{vehicleTypeId}, #{vehicleTypeName}, #{partyName}, #{partyPhone})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DispatchAccidentVehicle vehicle);

    @Select("SELECT a.* FROM dispatch_accident_vehicle a "
            + "INNER JOIN dispatch_order o ON o.id = a.dispatch_order_id "
            + "WHERE o.status IN ('PENDING','DISPATCHED','ACCEPTED') "
            + "ORDER BY o.id DESC, a.sort_order ASC, a.id ASC")
    List<DispatchAccidentVehicle> findAllOnActiveOrders();

    /** 原子抢占：仅当该车仍未被认领时才成功（返回受影响行数）。 */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = #{assignmentId}, handle_status = 'HANDLING', claimed_at = NOW() "
            + "WHERE id = #{accidentVehicleId} AND dispatch_order_id = #{orderId} "
            + "AND handle_status = 'PENDING' AND handle_assignment_id IS NULL")
    int claimIfFree(@Param("orderId") Long orderId,
                    @Param("accidentVehicleId") Long accidentVehicleId,
                    @Param("assignmentId") Long assignmentId);

    /** 施救员主动释放：仅当仍归属该派车时成功。 */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = NULL, handle_status = 'PENDING', claimed_at = NULL "
            + "WHERE id = #{id} AND handle_assignment_id = #{assignmentId}")
    int release(@Param("id") Long id, @Param("assignmentId") Long assignmentId);

    /** 退单 / 派车失效：释放该派车名下全部认领。 */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = NULL, handle_status = 'PENDING', claimed_at = NULL "
            + "WHERE dispatch_order_id = #{orderId} AND handle_assignment_id = #{assignmentId} "
            + "AND handle_status = 'HANDLING'")
    int releaseAllByAssignment(@Param("orderId") Long orderId, @Param("assignmentId") Long assignmentId);

    /** 调度员强制改派（无视当前归属，仅用于未终态车辆）。 */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = #{assignmentId}, handle_status = 'HANDLING', claimed_at = NOW() "
            + "WHERE id = #{id} AND dispatch_order_id = #{orderId} AND handle_status = 'HANDLING'")
    int forceAssign(@Param("orderId") Long orderId,
                    @Param("id") Long id,
                    @Param("assignmentId") Long assignmentId);

    /** 调度员强制释放。 */
    @Update("UPDATE dispatch_accident_vehicle "
            + "SET handle_assignment_id = NULL, handle_status = 'PENDING', claimed_at = NULL, "
            + "handle_remark = #{remark} "
            + "WHERE id = #{id} AND dispatch_order_id = #{orderId} AND handle_status = 'HANDLING'")
    int forceRelease(@Param("orderId") Long orderId, @Param("id") Long id, @Param("remark") String remark);

    @Update("UPDATE dispatch_accident_vehicle SET handle_status = #{status}, handle_remark = #{remark} "
            + "WHERE id = #{id}")
    int updateHandleStatus(@Param("id") Long id,
                           @Param("status") String status,
                           @Param("remark") String remark);
}
```

- [ ] **Step 3: 扩展现场记录 Mapper**

Replace `backend/src/main/java/com/example/backend/mapper/DispatchSceneVehicleMapper.java` body:

```java
package com.example.backend.mapper;

import com.example.backend.entity.DispatchSceneVehicle;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DispatchSceneVehicleMapper {

    @Select("SELECT * FROM dispatch_scene_vehicle WHERE dispatch_order_id = #{dispatchOrderId} ORDER BY sort_order, id")
    List<DispatchSceneVehicle> findByOrderId(Long dispatchOrderId);

    @Delete("DELETE FROM dispatch_scene_vehicle WHERE dispatch_order_id = #{dispatchOrderId}")
    int deleteByOrderId(Long dispatchOrderId);

    /** 只删除本次提交涉及的事故车记录，避免覆盖其他施救员的数据。 */
    @Delete("<script>DELETE FROM dispatch_scene_vehicle "
            + "WHERE dispatch_order_id = #{orderId} AND accident_vehicle_id IN "
            + "<foreach collection='accidentVehicleIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + "</script>")
    int deleteByOrderAndAccidentVehicleIds(@Param("orderId") Long orderId,
                                           @Param("accidentVehicleIds") List<Long> accidentVehicleIds);

    @Select("SELECT COUNT(1) FROM dispatch_scene_vehicle "
            + "WHERE dispatch_order_id = #{orderId} AND accident_vehicle_id = #{accidentVehicleId}")
    int countByOrderAndAccidentVehicle(@Param("orderId") Long orderId,
                                       @Param("accidentVehicleId") Long accidentVehicleId);

    @Insert("INSERT INTO dispatch_scene_vehicle (dispatch_order_id, assignment_id, accident_vehicle_id, plate_no, " +
            "vehicle_type, damage_desc, sort_order) VALUES (#{dispatchOrderId}, #{assignmentId}, #{accidentVehicleId}, " +
            "#{plateNo}, #{vehicleType}, #{damageDesc}, #{sortOrder})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DispatchSceneVehicle row);
}
```

- [ ] **Step 4: 扩展媒体 Mapper**

在 `backend/src/main/java/com/example/backend/mapper/DispatchMediaMapper.java` 的 `deleteById` 之前插入：

```java
    @Select("SELECT COUNT(1) FROM dispatch_media WHERE dispatch_order_id = #{orderId} "
            + "AND accident_vehicle_id = #{accidentVehicleId} AND biz_type = 'DAMAGE'")
    int countDamageByOrderAndAccidentVehicle(@Param("orderId") Long orderId,
                                             @Param("accidentVehicleId") Long accidentVehicleId);
```

- [ ] **Step 5: 编译验证**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q -DskipTests compile
```

Expected: `BUILD SUCCESS`（无输出即成功，`-q` 模式下只打印错误）。

- [ ] **Step 6: 提交**

```bash
git add backend/src/main/java/com/example/backend/entity/DispatchAccidentVehicle.java backend/src/main/java/com/example/backend/mapper/DispatchAccidentVehicleMapper.java backend/src/main/java/com/example/backend/mapper/DispatchSceneVehicleMapper.java backend/src/main/java/com/example/backend/mapper/DispatchMediaMapper.java
git commit -m "feat(mapper): 事故车认领条件更新与按车删除"
```

---

## Task 3: AccidentVehicleClaimService（认领规则核心）

**Files:**
- Create: `backend/src/main/java/com/example/backend/service/AccidentVehicleClaimService.java`
- Test: `backend/src/test/java/com/example/backend/service/AccidentVehicleClaimServiceTest.java`

**Interfaces:**
- Consumes: Task 2 的全部 Mapper 方法
- Produces:
  - `String PENDING/HANDLING/DONE/SELF_LEFT`（public static final）
  - `DispatchAccidentVehicle claim(Long orderId, Long accidentVehicleId, Long assignmentId)`
  - `void release(Long orderId, Long accidentVehicleId, Long assignmentId)`
  - `void forceRelease(Long orderId, Long accidentVehicleId, String remark)`
  - `void reassign(Long orderId, Long accidentVehicleId, Long toAssignmentId)`
  - `void markDone(Long orderId, Long accidentVehicleId, Long assignmentId)`
  - `void markSelfLeft(Long orderId, Long accidentVehicleId, Long assignmentIdOrNull, String remark)`
  - `int releaseAllByAssignment(Long orderId, Long assignmentId)`
  - `DispatchAccidentVehicle requireClaimedBy(Long orderId, Long accidentVehicleId, Long assignmentId)`
  - `void requireAllHandled(Long orderId)`
  - `void requireAllHandledBy(Long orderId, Long assignmentId)`
  - `void decorate(Long orderId, List<DispatchAccidentVehicle> rows)`

- [ ] **Step 1: 写失败测试**

Create `backend/src/test/java/com/example/backend/service/AccidentVehicleClaimServiceTest.java`:

```java
package com.example.backend.service;

import com.example.backend.entity.DispatchAccidentVehicle;
import com.example.backend.entity.DispatchVehicleAssignment;
import com.example.backend.entity.RescueVehicle;
import com.example.backend.entity.User;
import com.example.backend.mapper.DetainedVehicleMapper;
import com.example.backend.mapper.DispatchAccidentVehicleMapper;
import com.example.backend.mapper.DispatchMediaMapper;
import com.example.backend.mapper.DispatchSceneVehicleMapper;
import com.example.backend.mapper.DispatchVehicleAssignmentMapper;
import com.example.backend.mapper.RescueVehicleMapper;
import com.example.backend.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccidentVehicleClaimServiceTest {

    @Mock DispatchAccidentVehicleMapper accidentVehicleMapper;
    @Mock DispatchVehicleAssignmentMapper assignmentMapper;
    @Mock DispatchSceneVehicleMapper sceneVehicleMapper;
    @Mock DispatchMediaMapper mediaMapper;
    @Mock DetainedVehicleMapper detainedVehicleMapper;
    @Mock RescueVehicleMapper rescueVehicleMapper;
    @Mock UserMapper userMapper;
    @InjectMocks AccidentVehicleClaimService service;

    private DispatchVehicleAssignment assignment(Long id, String status, boolean checkedIn) {
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(id);
        a.setDispatchOrderId(1L);
        a.setVehicleId(5L);
        a.setRescuerId(9L);
        a.setStatus(status);
        if (checkedIn) {
            a.setCheckedInAt(LocalDateTime.now());
        }
        return a;
    }

    private DispatchAccidentVehicle vehicle(Long id, String plateNo, String status, Long assignmentId) {
        DispatchAccidentVehicle v = new DispatchAccidentVehicle();
        v.setId(id);
        v.setDispatchOrderId(1L);
        v.setPlateNo(plateNo);
        v.setHandleStatus(status);
        v.setHandleAssignmentId(assignmentId);
        return v;
    }

    @Test
    void claimSucceedsWhenVehicleIsFree() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L))
                .thenReturn(vehicle(12L, "浙F765531", "PENDING", null))
                .thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(accidentVehicleMapper.claimIfFree(1L, 12L, 50L)).thenReturn(1);

        DispatchAccidentVehicle result = service.claim(1L, 12L, 50L);

        assertEquals("HANDLING", result.getHandleStatus());
        assertEquals(50L, result.getHandleAssignmentId());
    }

    @Test
    void claimFailsWhenAlreadyClaimedByAnother() {
        DispatchVehicleAssignment other = assignment(60L, "ACCEPTED", true);
        RescueVehicle v = new RescueVehicle();
        v.setId(6L);
        v.setPlateNo("粤B·救援02");
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L))
                .thenReturn(vehicle(12L, "浙F765531", "PENDING", null))
                .thenReturn(vehicle(12L, "浙F765531", "HANDLING", 60L));
        when(accidentVehicleMapper.claimIfFree(1L, 12L, 50L)).thenReturn(0);
        when(assignmentMapper.findById(60L)).thenReturn(other);
        when(rescueVehicleMapper.findById(6L)).thenReturn(v);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.claim(1L, 12L, 50L));
        assertTrue(ex.getMessage().contains("已被"));
        assertTrue(ex.getMessage().contains("粤B·救援02"));
    }

    @Test
    void claimRequiresCheckin() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", false));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.claim(1L, 12L, 50L));
        assertEquals("请先签到", ex.getMessage());
    }

    @Test
    void claimRejectsRejectedAssignment() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "REJECTED", true));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.claim(1L, 12L, 50L));
        assertTrue(ex.getMessage().contains("不可操作"));
    }

    @Test
    void claimIsIdempotentForSameAssignment() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));

        DispatchAccidentVehicle result = service.claim(1L, 12L, 50L);

        assertEquals(50L, result.getHandleAssignmentId());
        verify(accidentVehicleMapper, never()).claimIfFree(anyLong(), anyLong(), anyLong());
    }

    @Test
    void claimRejectsDoneVehicle() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L))
                .thenReturn(vehicle(12L, "浙F765531", "PENDING", null))
                .thenReturn(vehicle(12L, "浙F765531", "DONE", 60L));
        when(accidentVehicleMapper.claimIfFree(1L, 12L, 50L)).thenReturn(0);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.claim(1L, 12L, 50L));
        assertTrue(ex.getMessage().contains("已拖离"));
    }

    @Test
    void releaseRejectsWhenBusinessDataExists() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(sceneVehicleMapper.countByOrderAndAccidentVehicle(1L, 12L)).thenReturn(1);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.release(1L, 12L, 50L));
        assertTrue(ex.getMessage().contains("不能释放"));
    }

    @Test
    void releaseClearsClaimWhenNoBusinessData() {
        when(assignmentMapper.findById(50L)).thenReturn(assignment(50L, "ACCEPTED", true));
        when(accidentVehicleMapper.findById(12L)).thenReturn(vehicle(12L, "浙F765531", "HANDLING", 50L));
        when(sceneVehicleMapper.countByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);
        when(mediaMapper.countDamageByOrderAndAccidentVehicle(1L, 12L)).thenReturn(0);

        service.release(1L, 12L, 50L);

        verify(accidentVehicleMapper).release(12L, 50L);
    }

    @Test
    void requireAllHandledListsUnfinishedPlates() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L),
                vehicle(13L, "浙F666551", "PENDING", null)));

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.requireAllHandled(1L));
        assertTrue(ex.getMessage().contains("1 辆"));
        assertTrue(ex.getMessage().contains("浙F666551"));
    }

    @Test
    void requireAllHandledPassesWhenAllTerminal() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of(
                vehicle(12L, "浙F765531", "DONE", 50L),
                vehicle(13L, "浙F666551", "SELF_LEFT", null)));

        assertDoesNotThrow(() -> service.requireAllHandled(1L));
    }

    @Test
    void requireAllHandledSkipsOrdersWithoutAccidentVehicles() {
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(List.of());

        assertDoesNotThrow(() -> service.requireAllHandled(1L));
    }

    @Test
    void markSelfLeftRequiresRemark() {
        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.markSelfLeft(1L, 12L, 50L, "  "));
        assertEquals("请填写免拖原因", ex.getMessage());
    }
}
```

- [ ] **Step 2: 运行测试确认失败**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q -Dtest=AccidentVehicleClaimServiceTest test
```

Expected: 编译失败，报 `cannot find symbol: class AccidentVehicleClaimService`。

- [ ] **Step 3: 实现服务**

Create `backend/src/main/java/com/example/backend/service/AccidentVehicleClaimService.java`:

```java
package com.example.backend.service;

import com.example.backend.entity.DetainedVehicle;
import com.example.backend.entity.DispatchAccidentVehicle;
import com.example.backend.entity.DispatchVehicleAssignment;
import com.example.backend.entity.RescueVehicle;
import com.example.backend.entity.User;
import com.example.backend.mapper.DetainedVehicleMapper;
import com.example.backend.mapper.DispatchAccidentVehicleMapper;
import com.example.backend.mapper.DispatchMediaMapper;
import com.example.backend.mapper.DispatchSceneVehicleMapper;
import com.example.backend.mapper.DispatchVehicleAssignmentMapper;
import com.example.backend.mapper.RescueVehicleMapper;
import com.example.backend.mapper.UserMapper;
import com.example.backend.util.PlateNos;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 事故车现场认领：唯一认领规则来源。
 * 一辆事故车同时只能被一辆救援车（派车记录）认领。
 */
@Service
public class AccidentVehicleClaimService {

    public static final String PENDING = "PENDING";
    public static final String HANDLING = "HANDLING";
    public static final String DONE = "DONE";
    public static final String SELF_LEFT = "SELF_LEFT";

    @Autowired
    private DispatchAccidentVehicleMapper accidentVehicleMapper;

    @Autowired
    private DispatchVehicleAssignmentMapper assignmentMapper;

    @Autowired
    private DispatchSceneVehicleMapper sceneVehicleMapper;

    @Autowired
    private DispatchMediaMapper mediaMapper;

    @Autowired
    private DetainedVehicleMapper detainedVehicleMapper;

    @Autowired
    private RescueVehicleMapper rescueVehicleMapper;

    @Autowired
    private UserMapper userMapper;

    /** 施救员认领：条件更新抢占，失败时回查归属给出可读原因。 */
    @Transactional
    public DispatchAccidentVehicle claim(Long orderId, Long accidentVehicleId, Long assignmentId) {
        requireAssignment(orderId, assignmentId, true);
        DispatchAccidentVehicle before = requireAccidentVehicle(orderId, accidentVehicleId);
        if (assignmentId.equals(before.getHandleAssignmentId())) {
            return before;
        }
        if (accidentVehicleMapper.claimIfFree(orderId, accidentVehicleId, assignmentId) > 0) {
            return requireAccidentVehicle(orderId, accidentVehicleId);
        }
        DispatchAccidentVehicle latest = requireAccidentVehicle(orderId, accidentVehicleId);
        if (DONE.equals(latest.getHandleStatus())) {
            throw new RuntimeException("该事故车已拖离：" + latest.getPlateNo());
        }
        if (SELF_LEFT.equals(latest.getHandleStatus())) {
            throw new RuntimeException("该事故车已标记自行驶离：" + latest.getPlateNo());
        }
        if (PENDING.equals(latest.getHandleStatus()) && latest.getHandleAssignmentId() == null) {
            throw new RuntimeException("认领失败，请重试");
        }
        throw new RuntimeException("该事故车已被 " + describeAssignment(latest.getHandleAssignmentId())
                + " 认领：" + latest.getPlateNo());
    }

    /** 施救员主动释放：仅处理中且无业务数据时允许。 */
    @Transactional
    public void release(Long orderId, Long accidentVehicleId, Long assignmentId) {
        requireAssignment(orderId, assignmentId, false);
        DispatchAccidentVehicle av = requireClaimedBy(orderId, accidentVehicleId, assignmentId);
        if (!HANDLING.equals(av.getHandleStatus())) {
            throw new RuntimeException("该事故车已处理，不能释放：" + av.getPlateNo());
        }
        if (hasBusinessData(orderId, av)) {
            throw new RuntimeException("该事故车已有现场或入库记录，不能释放：" + av.getPlateNo());
        }
        accidentVehicleMapper.release(accidentVehicleId, assignmentId);
    }

    /** 调度员强制释放：无视业务数据限制。 */
    @Transactional
    public void forceRelease(Long orderId, Long accidentVehicleId, String remark) {
        DispatchAccidentVehicle av = requireAccidentVehicle(orderId, accidentVehicleId);
        if (!HANDLING.equals(av.getHandleStatus())) {
            throw new RuntimeException("仅处理中的事故车可释放：" + av.getPlateNo());
        }
        accidentVehicleMapper.forceRelease(orderId, accidentVehicleId,
                remark == null || remark.isBlank() ? "调度员释放" : remark.trim());
    }

    /** 调度员强制改派：仅处理中的车辆。 */
    @Transactional
    public void reassign(Long orderId, Long accidentVehicleId, Long toAssignmentId) {
        requireAssignment(orderId, toAssignmentId, false);
        DispatchAccidentVehicle av = requireAccidentVehicle(orderId, accidentVehicleId);
        if (DONE.equals(av.getHandleStatus()) || SELF_LEFT.equals(av.getHandleStatus())) {
            throw new RuntimeException("事故车已完成，不能改派：" + av.getPlateNo());
        }
        if (accidentVehicleMapper.forceAssign(orderId, accidentVehicleId, toAssignmentId) == 0) {
            throw new RuntimeException("改派失败，仅处理中的事故车可改派：" + av.getPlateNo());
        }
    }

    /** 入库成功或手动标记已拖离。 */
    @Transactional
    public void markDone(Long orderId, Long accidentVehicleId, Long assignmentId) {
        DispatchAccidentVehicle av = requireClaimedBy(orderId, accidentVehicleId, assignmentId);
        if (DONE.equals(av.getHandleStatus()) || SELF_LEFT.equals(av.getHandleStatus())) {
            return;
        }
        accidentVehicleMapper.updateHandleStatus(accidentVehicleId, DONE, null);
    }

    /** 标记自行驶离免拖。assignmentId 为 null 表示调度员操作。 */
    @Transactional
    public void markSelfLeft(Long orderId, Long accidentVehicleId, Long assignmentId, String remark) {
        if (remark == null || remark.isBlank()) {
            throw new RuntimeException("请填写免拖原因");
        }
        DispatchAccidentVehicle av = assignmentId == null
                ? requireAccidentVehicle(orderId, accidentVehicleId)
                : requireClaimedBy(orderId, accidentVehicleId, assignmentId);
        if (DONE.equals(av.getHandleStatus())) {
            throw new RuntimeException("该事故车已拖离，不能标记免拖：" + av.getPlateNo());
        }
        accidentVehicleMapper.updateHandleStatus(accidentVehicleId, SELF_LEFT, remark.trim());
    }

    @Transactional
    public int releaseAllByAssignment(Long orderId, Long assignmentId) {
        if (orderId == null || assignmentId == null) {
            return 0;
        }
        return accidentVehicleMapper.releaseAllByAssignment(orderId, assignmentId);
    }

    /** 写操作前置校验：该车必须由当前派车认领。 */
    public DispatchAccidentVehicle requireClaimedBy(Long orderId, Long accidentVehicleId, Long assignmentId) {
        DispatchAccidentVehicle av = requireAccidentVehicle(orderId, accidentVehicleId);
        if (assignmentId == null || !assignmentId.equals(av.getHandleAssignmentId())) {
            throw new RuntimeException("请先认领该事故车：" + av.getPlateNo());
        }
        return av;
    }

    /** 整单完成前置：所有事故车必须已终态。 */
    public void requireAllHandled(Long orderId) {
        List<DispatchAccidentVehicle> rows = accidentVehicleMapper.findByOrderId(orderId);
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<String> unfinished = new ArrayList<>();
        for (DispatchAccidentVehicle row : rows) {
            if (row == null) {
                continue;
            }
            if (!DONE.equals(row.getHandleStatus()) && !SELF_LEFT.equals(row.getHandleStatus())) {
                unfinished.add(row.getPlateNo());
            }
        }
        if (!unfinished.isEmpty()) {
            throw new RuntimeException("还有 " + unfinished.size() + " 辆事故车未处理："
                    + String.join("、", unfinished));
        }
    }

    /** 移动端完成前置：我认领的事故车必须已终态（一辆未认领则跳过）。 */
    public void requireAllHandledBy(Long orderId, Long assignmentId) {
        List<DispatchAccidentVehicle> rows = accidentVehicleMapper.findByOrderId(orderId);
        if (rows == null || rows.isEmpty() || assignmentId == null) {
            return;
        }
        List<String> unfinished = new ArrayList<>();
        for (DispatchAccidentVehicle row : rows) {
            if (row == null || !assignmentId.equals(row.getHandleAssignmentId())) {
                continue;
            }
            if (!DONE.equals(row.getHandleStatus()) && !SELF_LEFT.equals(row.getHandleStatus())) {
                unfinished.add(row.getPlateNo());
            }
        }
        if (!unfinished.isEmpty()) {
            throw new RuntimeException("我负责的事故车还有 " + unfinished.size() + " 辆未处理："
                    + String.join("、", unfinished));
        }
    }

    /** 填充认领人车牌与姓名，供 PC 与移动端共用。 */
    public void decorate(Long orderId, List<DispatchAccidentVehicle> rows) {
        if (rows == null || rows.isEmpty() || orderId == null) {
            return;
        }
        List<DispatchVehicleAssignment> assignments = assignmentMapper.findByOrderId(orderId);
        Map<Long, DispatchVehicleAssignment> byId = new LinkedHashMap<>();
        if (assignments != null) {
            for (DispatchVehicleAssignment a : assignments) {
                if (a != null && a.getId() != null) {
                    byId.put(a.getId(), a);
                }
            }
        }
        Map<Long, String> plates = new LinkedHashMap<>();
        Map<Long, String> names = new LinkedHashMap<>();
        for (DispatchAccidentVehicle row : rows) {
            if (row == null || row.getHandleAssignmentId() == null) {
                continue;
            }
            DispatchVehicleAssignment a = byId.get(row.getHandleAssignmentId());
            if (a == null) {
                continue;
            }
            if (a.getVehicleId() != null) {
                String plate = plates.computeIfAbsent(a.getVehicleId(), id -> {
                    RescueVehicle v = rescueVehicleMapper.findById(id);
                    return v == null ? null : v.getPlateNo();
                });
                row.setHandleVehiclePlate(plate);
            }
            if (a.getRescuerId() != null) {
                String name = names.computeIfAbsent(a.getRescuerId(), id -> {
                    User u = userMapper.findById(id);
                    if (u == null) {
                        return null;
                    }
                    return u.getRealName() != null && !u.getRealName().isBlank()
                            ? u.getRealName() : u.getUsername();
                });
                row.setHandleRescuerName(name);
            }
        }
    }

    private DispatchAccidentVehicle requireAccidentVehicle(Long orderId, Long accidentVehicleId) {
        if (accidentVehicleId == null) {
            throw new RuntimeException("事故车辆无效");
        }
        DispatchAccidentVehicle av = accidentVehicleMapper.findById(accidentVehicleId);
        if (av == null || !orderId.equals(av.getDispatchOrderId())) {
            throw new RuntimeException("事故车辆不属于该工单");
        }
        return av;
    }

    private DispatchVehicleAssignment requireAssignment(Long orderId, Long assignmentId, boolean needCheckedIn) {
        if (assignmentId == null) {
            throw new RuntimeException("无权操作该工单");
        }
        DispatchVehicleAssignment a = assignmentMapper.findById(assignmentId);
        if (a == null || !orderId.equals(a.getDispatchOrderId())) {
            throw new RuntimeException("无权操作该工单");
        }
        if ("REJECTED".equals(a.getStatus()) || "ABORTED".equals(a.getStatus())
                || "COMPLETED".equals(a.getStatus())) {
            throw new RuntimeException("当前派车状态不可操作");
        }
        if (needCheckedIn && a.getCheckedInAt() == null) {
            throw new RuntimeException("请先签到");
        }
        return a;
    }

    private String describeAssignment(Long assignmentId) {
        if (assignmentId == null) {
            return "其他救援车";
        }
        DispatchVehicleAssignment a = assignmentMapper.findById(assignmentId);
        if (a == null) {
            return "其他救援车";
        }
        if (a.getVehicleId() != null) {
            RescueVehicle v = rescueVehicleMapper.findById(a.getVehicleId());
            if (v != null && v.getPlateNo() != null) {
                return v.getPlateNo();
            }
        }
        return "其他救援车";
    }

    private boolean hasBusinessData(Long orderId, DispatchAccidentVehicle av) {
        if (sceneVehicleMapper.countByOrderAndAccidentVehicle(orderId, av.getId()) > 0) {
            return true;
        }
        if (mediaMapper.countDamageByOrderAndAccidentVehicle(orderId, av.getId()) > 0) {
            return true;
        }
        String needle = PlateNos.normalize(av.getPlateNo());
        if (needle.isEmpty()) {
            return false;
        }
        for (DetainedVehicle dv : detainedVehicleMapper.findAllInYardByDispatchOrderId(orderId)) {
            if (dv != null && needle.equals(PlateNos.normalize(dv.getPlateNo()))) {
                return true;
            }
        }
        return false;
    }
}
```

- [ ] **Step 4: 运行测试确认通过**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q -Dtest=AccidentVehicleClaimServiceTest test
```

Expected: focused `AccidentVehicleClaimServiceTest` all green (12 initial tests)

- [ ] **Step 5: 提交**

```bash
git add backend/src/main/java/com/example/backend/service/AccidentVehicleClaimService.java backend/src/test/java/com/example/backend/service/AccidentVehicleClaimServiceTest.java
git commit -m "feat(claim): 事故车认领服务（原子抢占 + 终态校验）"
```

---

## Task 4: RescuerMobileService 写操作收紧

**Files:**
- Modify: `backend/src/main/java/com/example/backend/service/RescuerMobileService.java`
- Modify: `backend/src/main/java/com/example/backend/dto/RescuerTaskDetail.java`
- Test: `backend/src/test/java/com/example/backend/service/RescuerMobileServiceTest.java`

**Interfaces:**
- Consumes: `AccidentVehicleClaimService.requireClaimedBy/claim/markDone/decorate`
- Produces:
  - `RescuerTaskDetail.assignmentId`（Long）
  - `RescuerMobileService.getTask` 返回 `order.accidentVehicles` 已 `decorate`
  - `saveScene` 仅允许提交我认领的车；删除范围限定为本次提交的事故车
  - `detainIn` 要求该车牌由我认领，成功后事故车置 `DONE`

- [ ] **Step 1: 写失败测试**

在 `backend/src/test/java/com/example/backend/service/RescuerMobileServiceTest.java` 顶部 import 区补充：

```java
import com.example.backend.mapper.DetainedVehicleMapper;
```

在 `@Mock com.example.backend.support.SceneVehicleAssembler sceneVehicleAssembler;` 之后新增：

```java
    @Mock AccidentVehicleClaimService claimService;
```

在类末尾（最后一个 `}` 之前）追加测试：

```java
    @Test
    void saveSceneRejectsUnclaimedAccidentVehicle() {
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findByOrderIdAndRescuerId(1L, 9L)).thenReturn(a);
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);

        DispatchAccidentVehicle av = new DispatchAccidentVehicle();
        av.setId(12L);
        av.setDispatchOrderId(1L);
        av.setPlateNo("浙F765531");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(java.util.List.of(av));

        SceneVehicleItem item = new SceneVehicleItem();
        item.setAccidentVehicleId(12L);
        item.setPlateNo("浙F765531");
        SceneRequest req = new SceneRequest();
        req.setVehicles(java.util.List.of(item));

        doThrow(new RuntimeException("请先认领该事故车：浙F765531"))
                .when(claimService).requireClaimedBy(1L, 12L, 50L);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.saveScene(9L, 1L, req));
        assertTrue(ex.getMessage().contains("认领"));
        verify(sceneVehicleMapper, never()).insert(any());
    }

    @Test
    void saveSceneDeletesOnlySubmittedAccidentVehicles() {
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findByOrderIdAndRescuerId(1L, 9L)).thenReturn(a);
        DispatchFieldRecord record = new DispatchFieldRecord();
        record.setId(70L);
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(record);

        SceneVehicleItem item = new SceneVehicleItem();
        item.setAccidentVehicleId(12L);
        item.setPlateNo("浙F765531");
        SceneRequest req = new SceneRequest();
        req.setVehicles(java.util.List.of(item));

        service.saveScene(9L, 1L, req);

        verify(sceneVehicleMapper).deleteByOrderAndAccidentVehicleIds(eq(1L), argThat(ids ->
                ids.size() == 1 && ids.contains(12L)));
        verify(sceneVehicleMapper, never()).deleteByOrderId(any());
    }

    @Test
    void detainInRejectsVehicleClaimedByAnother() {
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findByOrderIdAndRescuerId(1L, 9L)).thenReturn(a);
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);

        DispatchAccidentVehicle av = new DispatchAccidentVehicle();
        av.setId(12L);
        av.setDispatchOrderId(1L);
        av.setPlateNo("浙F765531");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(java.util.List.of(av));
        doThrow(new RuntimeException("请先认领该事故车：浙F765531"))
                .when(claimService).requireClaimedBy(1L, 12L, 50L);

        DetainInRequest req = new DetainInRequest();
        req.setPlateNo("浙F765531");
        req.setParkingLotId(1L);

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.detainIn(9L, 1L, req));
        assertTrue(ex.getMessage().contains("认领"));
        verify(detainedVehicleService, never()).checkIn(any(), anyLong());
    }

    @Test
    void detainInMarksAccidentVehicleDone() {
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findByOrderIdAndRescuerId(1L, 9L)).thenReturn(a);
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);

        DispatchAccidentVehicle av = new DispatchAccidentVehicle();
        av.setId(12L);
        av.setDispatchOrderId(1L);
        av.setPlateNo("浙F765531");
        when(accidentVehicleMapper.findByOrderId(1L)).thenReturn(java.util.List.of(av));

        User user = new User();
        user.setId(9L);
        user.setRealName("施救员演示");
        when(userMapper.findById(9L)).thenReturn(user);
        when(detainedVehicleService.checkIn(any(), eq(9L))).thenReturn(new DetainedVehicle());
        when(fieldRecordMapper.findByAssignmentId(50L)).thenReturn(null);
        ParkingLot lot = new ParkingLot();
        lot.setId(1L);
        lot.setName("城北停车场");
        when(parkingLotService.findById(1L)).thenReturn(lot);

        DetainInRequest req = new DetainInRequest();
        req.setPlateNo("浙F765531");
        req.setParkingLotId(1L);

        service.detainIn(9L, 1L, req);

        verify(claimService).markDone(1L, 12L, 50L);
    }

    @Test
    void addDamageMediaRejectsAccidentVehicleOfAnother() {
        DispatchVehicleAssignment a = assignment("ACCEPTED");
        when(assignmentMapper.findByOrderIdAndRescuerId(1L, 9L)).thenReturn(a);
        doThrow(new RuntimeException("请先认领该事故车：浙F765531"))
                .when(claimService).requireClaimedBy(1L, 12L, 50L);

        org.springframework.mock.web.MockMultipartFile file =
                new org.springframework.mock.web.MockMultipartFile(
                        "file", "damage.jpg", "image/jpeg", new byte[]{1});

        RuntimeException ex = assertThrows(RuntimeException.class,
                () -> service.addMedia(9L, 1L, "DAMAGE", 12L, file));
        assertTrue(ex.getMessage().contains("认领"));
        verify(mediaMapper, never()).insert(any());
    }
```

- [ ] **Step 2: 运行测试确认失败**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q -Dtest=RescuerMobileServiceTest test
```

Expected: 编译失败，报 `cannot find symbol: variable claimService` 或 `deleteByOrderAndAccidentVehicleIds`。

- [ ] **Step 3: 修改 DTO**

Replace `backend/src/main/java/com/example/backend/dto/RescuerTaskDetail.java` body:

```java
package com.example.backend.dto;

import com.example.backend.entity.DispatchFieldRecord;
import com.example.backend.entity.DispatchOrder;
import com.example.backend.entity.DispatchOrderEvaluation;
import lombok.Data;

import java.util.List;

@Data
public class RescuerTaskDetail {
    private DispatchOrder order;
    private DispatchFieldRecord fieldRecord;
    private AssignedVehicleSnapshot assignedVehicle;
    private DispatchOrderEvaluation evaluation;
    private List<SceneVehicleVO> sceneVehicles;
    /** 当前施救员在该工单上的派车记录 id，用于识别「我认领的事故车」。 */
    private Long assignmentId;
}
```

- [ ] **Step 4: 修改 RescuerMobileService**

在 `backend/src/main/java/com/example/backend/service/RescuerMobileService.java` 的 `@Autowired private SceneVehicleAssembler sceneVehicleAssembler;` 之后注入：

```java
    @Autowired
    private AccidentVehicleClaimService claimService;
```

修改 `getTask` 中事故车赋值段落（原 `var accidentVehicles = ...` 三行）为：

```java
        var accidentVehicles = accidentVehicleMapper.findByOrderId(orderId);
        order.setAccidentVehicles(accidentVehicles == null ? List.of() : accidentVehicles);
        claimService.decorate(orderId, order.getAccidentVehicles());
```

并在 `detail.setSceneVehicles(sceneVehicleAssembler.assemble(orderId));` 之前插入：

```java
        detail.setAssignmentId(assignment.getId());
```

修改 `saveScene`：把 `validateSceneVehicles(orderId, items);` 调用改为 `validateSceneVehicles(orderId, items, assignment.getId());`，并把 `sceneVehicleMapper.deleteByOrderId(orderId);` 改为：

```java
            List<Long> submittedIds = items.stream()
                    .filter(java.util.Objects::nonNull)
                    .map(SceneVehicleItem::getAccidentVehicleId)
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());
            if (!submittedIds.isEmpty()) {
                sceneVehicleMapper.deleteByOrderAndAccidentVehicleIds(orderId, submittedIds);
            }
```

替换 `validateSceneVehicles` 方法整体：

```java
    private void validateSceneVehicles(Long orderId, List<SceneVehicleItem> items, Long assignmentId) {
        List<DispatchAccidentVehicle> vehicles = accidentVehicleMapper.findByOrderId(orderId);
        if (vehicles == null || vehicles.isEmpty()) {
            return;
        }
        for (SceneVehicleItem item : items) {
            if (item == null) {
                continue;
            }
            if (item.getAccidentVehicleId() == null) {
                throw new RuntimeException("请选择事故车辆");
            }
            claimService.requireClaimedBy(orderId, item.getAccidentVehicleId(), assignmentId);
        }
    }
```

修改 `detainIn`：把 `if (!matchesAccidentVehicle(orderId, plate)) { throw ... }` 替换为：

```java
        DispatchAccidentVehicle target = findAccidentVehicleByPlate(orderId, plate);
        if (target == null) {
            throw new RuntimeException("车牌与工单事故车不一致");
        }
        claimService.requireClaimedBy(orderId, target.getId(), assignment.getId());
```

在 `upsert(record);` 之前插入：

```java
        claimService.markDone(orderId, target.getId(), assignment.getId());
```

新增私有方法（放在 `matchesAccidentVehicle` 之后）：

```java
    private DispatchAccidentVehicle findAccidentVehicleByPlate(Long orderId, String plate) {
        List<DispatchAccidentVehicle> vehicles = accidentVehicleMapper.findByOrderId(orderId);
        if (vehicles == null || vehicles.isEmpty() || plate == null) {
            return null;
        }
        String needle = PlateNos.normalize(plate);
        for (DispatchAccidentVehicle av : vehicles) {
            if (av != null && needle.equals(PlateNos.normalize(av.getPlateNo()))) {
                return av;
            }
        }
        return null;
    }
```

修改 `addMedia`：把 `requireOrderAccidentVehicle(orderId, accidentVehicleId);` 替换为：

```java
            claimService.requireClaimedBy(orderId, accidentVehicleId, assignment.getId());
```

- [ ] **Step 5: 运行测试确认通过**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q -Dtest=RescuerMobileServiceTest test
```

Expected: 全部通过，`Failures: 0, Errors: 0`。若原有测试因新增 `claimService` 交互而失败，检查失败用例是否需要补 `when(claimService...)` stub。

- [ ] **Step 6: 提交**

```bash
git add backend/src/main/java/com/example/backend/service/RescuerMobileService.java backend/src/main/java/com/example/backend/dto/RescuerTaskDetail.java backend/src/test/java/com/example/backend/service/RescuerMobileServiceTest.java
git commit -m "feat(rescuer): 现场采集/入库/拍照按认领范围收紧"
```

---

## Task 5: DispatchOrderService 完成校验与释放

**Files:**
- Modify: `backend/src/main/java/com/example/backend/service/DispatchOrderService.java`
- Test: `backend/src/test/java/com/example/backend/service/DispatchOrderServiceTest.java`

**Interfaces:**
- Consumes: `AccidentVehicleClaimService.requireAllHandled/requireAllHandledBy/releaseAllByAssignment/decorate`
- Produces: `complete(Long orderId)` 与 `complete(Long orderId, Long rescuerId)` 增加终态前置；`reject` 释放认领；`enrich` 填充认领展示字段

- [ ] **Step 1: 写失败测试**

在 `backend/src/test/java/com/example/backend/service/DispatchOrderServiceTest.java` 的 `@Mock DispatchAccidentVehicleMapper accidentVehicleMapper;` 之后新增：

```java
    @Mock AccidentVehicleClaimService claimService;
```

在类末尾追加：

```java
    @Test
    void completeBlockedWhenAccidentVehicleUnhandled() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        doThrow(new RuntimeException("还有 1 辆事故车未处理：浙F666551"))
                .when(claimService).requireAllHandled(1L);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.complete(1L));
        assertTrue(ex.getMessage().contains("未处理"));
    }

    @Test
    void completeAllowedWhenAllAccidentVehiclesHandled() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(50L);
        a.setStatus("COMPLETED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(a));

        assertDoesNotThrow(() -> service.complete(1L));
        verify(dispatchOrderMapper).update(order);
    }

    @Test
    void rejectReleasesClaimsOfAssignment() {
        DispatchOrder order = new DispatchOrder();
        order.setId(1L);
        order.setStatus("DISPATCHED");
        DispatchVehicleAssignment a = new DispatchVehicleAssignment();
        a.setId(50L);
        a.setDispatchOrderId(1L);
        a.setVehicleId(5L);
        a.setRescuerId(9L);
        a.setStatus("ACCEPTED");
        when(dispatchOrderMapper.findById(1L)).thenReturn(order);
        when(assignmentMapper.findByOrderIdAndRescuerId(1L, 9L)).thenReturn(a);
        when(assignmentMapper.findByOrderId(1L)).thenReturn(List.of(a));
        when(assignmentMapper.countActiveByVehicleId(5L)).thenReturn(0);

        service.reject(1L, 9L, "车辆故障");

        verify(claimService).releaseAllByAssignment(1L, 50L);
    }
```

- [ ] **Step 2: 运行测试确认失败**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q -Dtest=DispatchOrderServiceTest test
```

Expected: 编译失败，报 `cannot find symbol: variable claimService`。

- [ ] **Step 3: 修改 DispatchOrderService**

在 `@Autowired private com.example.backend.support.SceneVehicleAssembler sceneVehicleAssembler;` 之后注入：

```java
    @Autowired
    private AccidentVehicleClaimService claimService;
```

修改 `complete(Long orderId)`：在 `requireOrder(orderId);` 之后插入：

```java
        claimService.requireAllHandled(orderId);
```

修改 `complete(Long orderId, Long rescuerId)`：在 `requireOrder(orderId);` 之后插入：

```java
        claimService.requireAllHandledBy(orderId, requireAssignmentForRescuer(orderId, rescuerId).getId());
```

注意：紧随其后的 `DispatchVehicleAssignment a = requireAssignmentForRescuer(orderId, rescuerId);` 会重复查询。把该方法改为复用同一个对象——整段替换为：

```java
    @Transactional
    public void complete(Long orderId, Long rescuerId) {
        requireOrder(orderId);
        DispatchVehicleAssignment a = requireAssignmentForRescuer(orderId, rescuerId);
        claimService.requireAllHandledBy(orderId, a.getId());
        if ("ACCEPTED".equals(a.getStatus())) {
            if (a.getCheckedInAt() == null) {
                throw new RuntimeException("请先签到再完成");
            }
        } else if (!"DISPATCHED".equals(a.getStatus())) {
            throw new RuntimeException("当前状态不可完成");
        }
        Long vehicleId = a.getVehicleId();
        a.setStatus("COMPLETED");
        a.setCompletedAt(LocalDateTime.now());
        assignmentMapper.update(a);
        refreshOrderStatus(orderId);
        releaseVehicleIfUnused(vehicleId);
    }
```

修改 `reject`：在 `releaseVehicleIfUnused(vehicleId);` 之前插入：

```java
        claimService.releaseAllByAssignment(orderId, a.getId());
```

修改 `enrich`：在 `order.setAccidentVehicles(accidentVehicles == null ? List.of() : accidentVehicles);` 之后插入：

```java
        claimService.decorate(order.getId(), order.getAccidentVehicles());
```

- [ ] **Step 4: 运行测试确认通过**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q -Dtest=DispatchOrderServiceTest test
```

Expected: 全部通过。若旧用例因 `claimService` 交互失败，在该用例里补 `doNothing().when(claimService).requireAllHandled(anyLong());` 之类的 stub（按报错提示的调用点补）。

- [ ] **Step 5: 全量后端测试**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q test
```

Expected: `Failures: 0, Errors: 0`（所有测试类）。

- [ ] **Step 6: 提交**

```bash
git add backend/src/main/java/com/example/backend/service/DispatchOrderService.java backend/src/test/java/com/example/backend/service/DispatchOrderServiceTest.java
git commit -m "feat(dispatch): 完成前置校验事故车终态 + 退单释放认领"
```

---

## Task 6: Controller 端点

**Files:**
- Create: `backend/src/main/java/com/example/backend/dto/SelfLeftRequest.java`
- Modify: `backend/src/main/java/com/example/backend/controller/RescuerMobileController.java`
- Modify: `backend/src/main/java/com/example/backend/controller/DispatchController.java`

**Interfaces:**
- Consumes: `AccidentVehicleClaimService`、`DispatchVehicleAssignmentMapper.findById`
- Produces HTTP 端点：
  - `POST /api/mobile/rescuer/tasks/{orderId}/accident-vehicles/{avId}/claim`
  - `POST /api/mobile/rescuer/tasks/{orderId}/accident-vehicles/{avId}/release`
  - `POST /api/mobile/rescuer/tasks/{orderId}/accident-vehicles/{avId}/done`
  - `POST /api/mobile/rescuer/tasks/{orderId}/accident-vehicles/{avId}/self-left`（body `{remark}`）
  - `POST /api/dispatch/{orderId}/accident-vehicles/{avId}/reassign`（body `{assignmentId}`）
  - `POST /api/dispatch/{orderId}/accident-vehicles/{avId}/release`
  - `POST /api/dispatch/{orderId}/accident-vehicles/{avId}/self-left`（body `{remark}`）

- [ ] **Step 1: 新建请求 DTO**

Create `backend/src/main/java/com/example/backend/dto/SelfLeftRequest.java`:

```java
package com.example.backend.dto;

import lombok.Data;

@Data
public class SelfLeftRequest {
    private String remark;
}
```

同时新建 `backend/src/main/java/com/example/backend/dto/ReassignAccidentVehicleRequest.java`:

```java
package com.example.backend.dto;

import lombok.Data;

@Data
public class ReassignAccidentVehicleRequest {
    private Long assignmentId;
}
```

- [ ] **Step 2: 移动端控制器新增端点**

在 `RescuerMobileController` 的 `@Autowired private UserMapper userMapper;` 之后注入：

```java
    @Autowired
    private com.example.backend.mapper.DispatchVehicleAssignmentMapper assignmentMapper;

    @Autowired
    private com.example.backend.service.AccidentVehicleClaimService claimService;
```

在 `complete` 方法之后插入：

```java
    private Long currentAssignmentId(Long orderId) {
        com.example.backend.entity.DispatchVehicleAssignment a =
                assignmentMapper.findByOrderIdAndRescuerId(orderId, currentUserId());
        if (a == null) {
            throw new RuntimeException("无权操作该工单");
        }
        return a.getId();
    }

    @PostMapping("/tasks/{orderId}/accident-vehicles/{avId}/claim")
    @PreAuthorize("hasAuthority('rescuer:claim')")
    public Result<com.example.backend.entity.DispatchAccidentVehicle> claimAccidentVehicle(
            @PathVariable Long orderId, @PathVariable Long avId) {
        try {
            Long assignmentId = currentAssignmentId(orderId);
            return Result.success(claimService.claim(orderId, avId, assignmentId));
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{orderId}/accident-vehicles/{avId}/release")
    @PreAuthorize("hasAuthority('rescuer:claim')")
    public Result<Void> releaseAccidentVehicle(
            @PathVariable Long orderId, @PathVariable Long avId) {
        try {
            claimService.release(orderId, avId, currentAssignmentId(orderId));
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{orderId}/accident-vehicles/{avId}/done")
    @PreAuthorize("hasAuthority('rescuer:scene')")
    public Result<Void> markAccidentVehicleDone(
            @PathVariable Long orderId, @PathVariable Long avId) {
        try {
            claimService.markDone(orderId, avId, currentAssignmentId(orderId));
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/tasks/{orderId}/accident-vehicles/{avId}/self-left")
    @PreAuthorize("hasAuthority('rescuer:scene')")
    public Result<Void> markAccidentVehicleSelfLeft(
            @PathVariable Long orderId, @PathVariable Long avId,
            @RequestBody com.example.backend.dto.SelfLeftRequest request) {
        try {
            String remark = request == null ? null : request.getRemark();
            claimService.markSelfLeft(orderId, avId, currentAssignmentId(orderId), remark);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
```

- [ ] **Step 3: PC 控制器新增端点**

在 `DispatchController` 的 `@Autowired private DispatchOrderService dispatchOrderService;` 之后注入：

```java
    @Autowired
    private com.example.backend.service.AccidentVehicleClaimService claimService;
```

在 `abort` 方法之后插入：

```java
    @PostMapping("/{orderId}/accident-vehicles/{avId}/reassign")
    @PreAuthorize("hasAuthority('dispatch:dispatch')")
    public Result<Void> reassignAccidentVehicle(
            @PathVariable Long orderId,
            @PathVariable Long avId,
            @RequestBody com.example.backend.dto.ReassignAccidentVehicleRequest request) {
        try {
            if (request == null || request.getAssignmentId() == null) {
                return Result.error("请选择救援车辆");
            }
            claimService.reassign(orderId, avId, request.getAssignmentId());
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{orderId}/accident-vehicles/{avId}/release")
    @PreAuthorize("hasAuthority('dispatch:dispatch')")
    public Result<Void> releaseAccidentVehicle(
            @PathVariable Long orderId, @PathVariable Long avId) {
        try {
            claimService.forceRelease(orderId, avId, "调度员释放");
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @PostMapping("/{orderId}/accident-vehicles/{avId}/self-left")
    @PreAuthorize("hasAuthority('dispatch:edit')")
    public Result<Void> markAccidentVehicleSelfLeft(
            @PathVariable Long orderId, @PathVariable Long avId,
            @RequestBody com.example.backend.dto.SelfLeftRequest request) {
        try {
            String remark = request == null ? null : request.getRemark();
            claimService.markSelfLeft(orderId, avId, null, remark);
            return Result.success(null);
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }
```

- [ ] **Step 4: 编译验证**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q -DskipTests compile
```

Expected: `BUILD SUCCESS`。

- [ ] **Step 5: 重启后端并验证权限生效**

停止旧后端进程（占用 8080 的 java），重新启动：

```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:Path = "$env:JAVA_HOME\bin;D:\cursorworkspace\.tools\apache-maven\bin;" + $env:Path
Start-Process -FilePath "D:\cursorworkspace\.tools\apache-maven\bin\mvn.cmd" -ArgumentList "-f","pom.xml","spring-boot:run" -WorkingDirectory "D:\cursorworkspace\backend" -RedirectStandardOutput "D:\cursorworkspace\.backend-run.log" -RedirectStandardError "D:\cursorworkspace\.backend-run.err.log" -WindowStyle Hidden
```

等待 8080 监听后，登录并确认新权限已进入 token 权限集：

```powershell
$body = @{ username = 'towdriver'; password = 'admin123' } | ConvertTo-Json
$r = Invoke-WebRequest -Uri "http://localhost:8080/api/auth/login" -Method Post -Body $body -ContentType "application/json" -UseBasicParsing
($r.Content | ConvertFrom-Json).data.permissions -contains 'rescuer:claim'
```

Expected: `True`。若为 `False`，说明 token 权限来自数据库 `role_permission`，检查 Task 1 Step 3 的权限 INSERT 是否执行成功。

- [ ] **Step 6: 提交**

```bash
git add backend/src/main/java/com/example/backend/controller/RescuerMobileController.java backend/src/main/java/com/example/backend/controller/DispatchController.java backend/src/main/java/com/example/backend/dto/SelfLeftRequest.java backend/src/main/java/com/example/backend/dto/ReassignAccidentVehicleRequest.java
git commit -m "feat(api): 事故车认领/释放/免拖/改派端点"
```

---

## Task 7: 移动端认领 UI

**Files:**
- Modify: `mobile-rescuer/src/api/rescuer.js`
- Modify: `mobile-rescuer/src/pages/task/detail.vue`
- Modify: `mobile-rescuer/src/pages/task/scene.vue`
- Modify: `mobile-rescuer/src/pages/task/park.vue`

**Interfaces:**
- Consumes: Task 6 的 4 个移动端端点；`RescuerTaskDetail.assignmentId`
- Produces: 详情页三段式（我负责的 / 待认领 / 他人已处理）；采集与入库只使用我认领的车

- [ ] **Step 1: 新增 API 函数**

在 `mobile-rescuer/src/api/rescuer.js` 的 `completeTask` 之后追加：

```javascript
export function claimAccidentVehicle(orderId, avId) {
  return request({
    url: `${PREFIX}/tasks/${orderId}/accident-vehicles/${avId}/claim`,
    method: 'POST'
  })
}

export function releaseAccidentVehicle(orderId, avId) {
  return request({
    url: `${PREFIX}/tasks/${orderId}/accident-vehicles/${avId}/release`,
    method: 'POST'
  })
}

export function markAccidentVehicleDone(orderId, avId) {
  return request({
    url: `${PREFIX}/tasks/${orderId}/accident-vehicles/${avId}/done`,
    method: 'POST'
  })
}

export function markAccidentVehicleSelfLeft(orderId, avId, remark) {
  return request({
    url: `${PREFIX}/tasks/${orderId}/accident-vehicles/${avId}/self-left`,
    method: 'POST',
    data: { remark }
  })
}
```

- [ ] **Step 2: 详情页模板改为三段式**

把 `mobile-rescuer/src/pages/task/detail.vue` 中「事故车辆」整段（`<view class="section-title" style="margin-top: 8px">事故车辆</view>` 到该 `v-for` 结束）替换为：

```html
      <view class="section-title" style="margin-top: 8px">事故车辆</view>

      <template v-if="hasAccidentVehicleRows">
        <template v-if="myAccidentVehicles.length">
          <view class="claim-group">我负责的</view>
          <view v-for="av in myAccidentVehicles" :key="'my-' + av.id" class="line">
            {{ av.plateNo || '-' }}
            · {{ av.vehicleTypeName || '未选车型' }}
            · {{ handleStatusText(av.handleStatus) }}
            · {{ av.partyName || '-' }}
          </view>
        </template>
        <view v-else class="line muted">尚未认领事故车</view>

        <template v-if="claimableVehicles.length">
          <view class="claim-group">待认领</view>
          <view v-for="av in claimableVehicles" :key="'todo-' + av.id" class="line claim-row">
            <text class="claim-plate">{{ av.plateNo || '-' }}</text>
            <text class="claim-type">{{ av.vehicleTypeName || '未选车型' }}</text>
            <button
              class="claim-btn"
              size="mini"
              :disabled="!canClaim || claiming === av.id"
              @click="onClaim(av)"
            >{{ claiming === av.id ? '认领中…' : '认领' }}</button>
          </view>
          <view v-if="!canClaim" class="line muted">签到后可认领事故车</view>
        </template>

        <template v-if="othersAccidentVehicles.length">
          <view class="claim-group">他人已处理</view>
          <view
            v-for="av in othersAccidentVehicles"
            :key="'other-' + av.id"
            class="line muted"
          >
            {{ av.plateNo || '-' }}
            · {{ handleStatusText(av.handleStatus) }}
            <text v-if="av.handleVehiclePlate">（{{ av.handleVehiclePlate }}）</text>
          </view>
        </template>
      </template>
      <view v-else class="line muted">暂无事故车</view>
```

- [ ] **Step 3: 详情页脚本增加认领逻辑**

在 `mobile-rescuer/src/pages/task/detail.vue` 的 import 行补充（与现有 `from '../../api/rescuer'` 合并）：

```javascript
import { claimAccidentVehicle } from '../../api/rescuer'
```

在 `const accidentVehicleRows = computed(...)` 之后追加：

```javascript
const assignmentId = ref(null)
const claiming = ref(null)

const hasAccidentVehicleRows = computed(() => (order.value?.accidentVehicles || []).length > 0)

const canClaim = computed(() => !!order.value?.checkedInAt)

const myAccidentVehicles = computed(() =>
  (order.value?.accidentVehicles || []).filter(
    (av) => assignmentId.value != null && av.handleAssignmentId === assignmentId.value
  )
)

const claimableVehicles = computed(() =>
  (order.value?.accidentVehicles || []).filter((av) => (av.handleStatus || 'PENDING') === 'PENDING')
)

const othersAccidentVehicles = computed(() => {
  const mine = myAccidentVehicles.value
  const free = claimableVehicles.value
  return (order.value?.accidentVehicles || []).filter(
    (av) => !mine.includes(av) && !free.includes(av)
  )
})

function handleStatusText(status) {
  const map = {
    PENDING: '待认领',
    HANDLING: '处理中',
    DONE: '已拖离',
    SELF_LEFT: '自行驶离'
  }
  return map[status] || '-'
}

async function onClaim(av) {
  if (!canClaim.value) {
    uni.showToast({ title: '请先签到', icon: 'none' })
    return
  }
  const confirmed = await new Promise((resolve) => {
    uni.showModal({
      title: '认领事故车',
      content: `确认认领 ${av.plateNo || '-'}？认领后其他施救员不可再操作该车。`,
      success: (r) => resolve(!!r.confirm),
      fail: () => resolve(false)
    })
  })
  if (!confirmed) return
  claiming.value = av.id
  try {
    await claimAccidentVehicle(id.value, av.id)
    uni.showToast({ title: '认领成功', icon: 'none' })
    await load()
  } catch (e) {
    uni.showToast({ title: e?.message || '认领失败', icon: 'none' })
  } finally {
    claiming.value = null
  }
}
```

在 `load()` 的两处（`silent` 分支与完整分支）给 `assignmentId` 赋值。`silent` 分支在 `assignedVehicle.value = res.data?.assignedVehicle || null` 之后插入：

```javascript
      assignmentId.value = res.data?.assignmentId ?? null
```

完整分支同样在 `assignedVehicle.value = res.data?.assignedVehicle || null` 之后插入同一行。

在 `<style>` 末尾追加：

```css
.claim-group {
  margin-top: 8px;
  font-size: 12px;
  color: #8a93a5;
}

.claim-row {
  display: flex;
  align-items: center;
  gap: 8px;
}

.claim-plate {
  flex: 0 0 auto;
}

.claim-type {
  flex: 1 1 auto;
  color: #8a93a5;
  font-size: 12px;
}

.claim-btn {
  flex: 0 0 auto;
  margin: 0;
}
```

- [ ] **Step 4: 采集页只处理我认领的车**

修改 `mobile-rescuer/src/pages/task/scene.vue` 的 `load()`：把

```javascript
    } else if (accidentVehicles.length) {
      vehicles.value = accidentVehicles.map((av, i) => ({
```

改为：

```javascript
    } else if (accidentVehicles.length) {
      const mine = accidentVehicles.filter((av) => av.handleAssignmentId === (data.assignmentId ?? null))
      vehicles.value = mine.map((av, i) => ({
```

同时把该分支末尾的 `}))` 保持不变（结构与原代码一致，只换数据源）。在该分支之后、`} else {` 之前插入：

```javascript
      if (!vehicles.value.length) {
        uni.showToast({ title: '请先认领事故车', icon: 'none' })
      }
```

- [ ] **Step 5: 入库页默认车辆收敛**

修改 `mobile-rescuer/src/pages/task/park.vue` 的 `loadTask()`：把

```javascript
    accidentVehicles.value = o?.accidentVehicles || []
```

改为：

```javascript
    const allAccidentVehicles = o?.accidentVehicles || []
    const aid = res.data?.assignmentId ?? null
    accidentVehicles.value = allAccidentVehicles.length
      ? allAccidentVehicles.filter((v) => v.handleAssignmentId === aid)
      : []
```

并在模板「工单事故车」提示处补未认领提示：把

```html
          <view v-if="accidentVehicles.length" class="hint">
            工单事故车：{{ accidentPlates }}
          </view>
```

改为：

```html
          <view v-if="accidentVehicles.length" class="hint">
            工单事故车：{{ accidentPlates }}
          </view>
          <view v-else class="hint">请先在任务详情认领事故车</view>
```

- [ ] **Step 6: 前端构建验证**

Run:

```powershell
Set-Location d:\cursorworkspace\mobile-rescuer; npm run build:h5 2>&1 | Select-Object -Last 15
```

Expected: 构建成功，无语法错误。若 `package.json` 无 `build:h5` 脚本，改为运行 `npm run dev:h5` 并在终端看到 `ready` 后按 Ctrl+C 结束，确认无编译错误。

- [ ] **Step 7: 提交**

```bash
git add mobile-rescuer/src/api/rescuer.js mobile-rescuer/src/pages/task/detail.vue mobile-rescuer/src/pages/task/scene.vue mobile-rescuer/src/pages/task/park.vue
git commit -m "feat(mobile): 事故车三段式认领 UI 与采集入库收敛"
```

---

## Task 8: PC 端认领看板

**Files:**
- Modify: `frontend/src/api/dispatch.js`
- Modify: `frontend/src/views/dispatch/DispatchDetail.vue`
- Modify: `backend/src/main/java/com/example/backend/mapper/DispatchAccidentVehicleMapper.java`（`forceAssign` 放开 `PENDING`）
- Modify: `backend/src/main/java/com/example/backend/service/AccidentVehicleClaimService.java`（`reassign` 文案）
- Modify: `backend/src/test/java/com/example/backend/service/AccidentVehicleClaimServiceTest.java`

**Interfaces:**
- Consumes: Task 6 的 3 个 PC 端点；`accidentVehicles[].handleStatus/handleAssignmentId/handleVehiclePlate/handleRescuerName/claimedAt`
- Produces: 详情页事故车认领看板（状态、归属、指定/改派、释放、免拖）+ 中止二次确认

- [ ] **Step 1: 新增 API 函数**

在 `frontend/src/api/dispatch.js` 末尾追加：

```javascript
export function reassignAccidentVehicle(orderId, avId, assignmentId) {
  return request.post(`/dispatch/${orderId}/accident-vehicles/${avId}/reassign`, { assignmentId })
}

export function releaseAccidentVehicle(orderId, avId) {
  return request.post(`/dispatch/${orderId}/accident-vehicles/${avId}/release`)
}

export function markAccidentVehicleSelfLeft(orderId, avId, remark) {
  return request.post(`/dispatch/${orderId}/accident-vehicles/${avId}/self-left`, { remark })
}
```

- [ ] **Step 2: 模板增加认领看板**

在 `frontend/src/views/dispatch/DispatchDetail.vue` 中「事故车辆」区块（`<div class="span-2">` + `<span class="label">事故车辆</span>`）之后插入：

```html
              <div v-if="displayAccidentVehicles.length" class="span-2">
                <span class="label">事故车认领</span>
                <ul class="claim-list">
                  <li
                    v-for="(av, idx) in displayAccidentVehicles"
                    :key="av.id || `av-${idx}`"
                    class="claim-item"
                  >
                    <span class="claim-plate">{{ av.plateNo || '—' }}</span>
                    <span class="claim-type">{{ av.vehicleTypeName || '未选车型' }}</span>
                    <span :class="['badge', claimBadgeClass(av.handleStatus)]">
                      {{ claimStatusLabel(av.handleStatus) }}
                    </span>
                    <span class="claim-owner">
                      <template v-if="av.handleAssignmentId">
                        {{ av.handleVehiclePlate || '—' }}
                        <template v-if="av.handleRescuerName"> / {{ av.handleRescuerName }}</template>
                      </template>
                      <template v-else>—</template>
                    </span>
                    <span v-if="av.claimedAt" class="claim-time">{{ formatTime(av.claimedAt) }}</span>
                    <span v-if="av.id && claimActionable(av) && claimBoardEditable" class="claim-actions" @click.stop>
                      <select
                        v-model="claimSelection[av.id]"
                        :disabled="!operableAssignments.length"
                      >
                        <option value="">选择救援车辆</option>
                        <option v-for="a in operableAssignments" :key="a.id" :value="a.id">
                          {{ a.vehiclePlate || a.vehicleId }}
                        </option>
                      </select>
                      <button
                        v-auth="'dispatch:dispatch'"
                        type="button"
                        class="secondary"
                        :disabled="!claimSelection[av.id] || !operableAssignments.length || claimActing === av.id"
                        @click="onReassign(av)"
                      >{{ av.handleAssignmentId ? '改派' : '指定' }}</button>
                      <button
                        v-if="av.handleStatus === 'HANDLING'"
                        v-auth="'dispatch:dispatch'"
                        type="button"
                        class="secondary"
                        :disabled="claimActing === av.id"
                        @click="onForceRelease(av)"
                      >释放</button>
                      <button
                        v-auth="'dispatch:edit'"
                        type="button"
                        class="secondary"
                        :disabled="claimActing === av.id"
                        @click="onSelfLeft(av)"
                      >免拖</button>
                    </span>
                  </li>
                </ul>
                <div v-if="actionError" class="error">{{ actionError }}</div>
              </div>
```

操作规则（后端约束，不可只按 `handleAssignmentId` 判断——`SELF_LEFT`/`DONE` 同样没有持有人）：

| 事故车状态 | 可用操作 |
|---|---|
| `PENDING` 且无归属 | 选择救援车 + 指定 + 免拖 |
| `HANDLING` | 选择救援车 + 改派 + 释放 + 免拖 |
| `DONE` / `SELF_LEFT` | 只读 |
| 工单 `ABORTED` / `COMPLETED` | 只读（`claimBoardEditable`） |

`operableAssignments` 只暴露 `DISPATCHED` / `ACCEPTED` 的派车记录（`REJECTED`/`ABORTED`/`COMPLETED` 会被后端以「当前派车状态不可操作」拒绝）。

- [ ] **Step 3: 脚本增加看板逻辑**

在 `frontend/src/views/dispatch/DispatchDetail.vue` 的 import 列表（`getDispatch, updateDispatch, assignDispatch, completeDispatch, abortDispatch`）中追加：

```javascript
  reassignAccidentVehicle,
  releaseAccidentVehicle,
  markAccidentVehicleSelfLeft
```

在 `const previewSrc = ref('')` 之后追加：

```javascript
const claimSelection = reactive({})
const claimActing = ref(null)
```

在 `function assignmentStatusLabel(status)` 之后追加：

```javascript
function claimStatusLabel(status) {
  const map = {
    PENDING: '待认领',
    HANDLING: '处理中',
    DONE: '已拖离',
    SELF_LEFT: '自行驶离'
  }
  return map[status] || '待认领'
}

function claimBadgeClass(status) {
  if (status === 'DONE' || status === 'SELF_LEFT') return 'badge-success'
  if (status === 'HANDLING') return 'badge-info'
  return 'badge-muted'
}

/**
 * 看板可选派车：仅 DISPATCHED / ACCEPTED 可被后端接受
 * （REJECTED / ABORTED / COMPLETED 会被拒绝：当前派车状态不可操作）。
 */
const operableAssignments = computed(() =>
  (order.value?.assignments || []).filter(
    (a) => a && (a.status === 'DISPATCHED' || a.status === 'ACCEPTED')
  )
)

/**
 * 看板可操作判定：待认领（无人认领）或处理中。
 * 不能只看 `!handleAssignmentId`——自行驶离 / 已拖离同样没有持有人。
 */
function claimActionable(av) {
  if (!av) return false
  if (av.handleStatus === 'HANDLING') return true
  return av.handleStatus === 'PENDING' && !av.handleAssignmentId
}

/** 中止/已完成工单只读，看板不出写操作（避免对终态工单发起写入）。 */
const claimBoardEditable = computed(() =>
  ['PENDING', 'DISPATCHED', 'ACCEPTED'].includes(order.value?.status)
)

const unhandledCount = computed(() =>
  displayAccidentVehicles.value.filter(
    (av) =>
      Boolean(av.id) &&
      av.handleStatus !== 'DONE' &&
      av.handleStatus !== 'SELF_LEFT'
  ).length
)

async function onReassign(av) {
  const assignmentId = claimSelection[av.id]
  if (!assignmentId) return
  claimActing.value = av.id
  claimError.value = ''
  try {
    await reassignAccidentVehicle(id.value, av.id, assignmentId)
    claimSelection[av.id] = ''
    await loadOrder()
  } catch (e) {
    claimError.value = e.response?.data?.message || e.message || '改派失败'
  } finally {
    claimActing.value = null
  }
}

async function onForceRelease(av) {
  claimActing.value = av.id
  claimError.value = ''
  try {
    await releaseAccidentVehicle(id.value, av.id)
    await loadOrder()
  } catch (e) {
    claimError.value = e.response?.data?.message || e.message || '释放失败'
  } finally {
    claimActing.value = null
  }
}

/** 调度员标记免拖（自行驶离）：原因必填。 */
async function onSelfLeft(av) {
  const input = window.prompt('请填写免拖原因（车主自行驶离）')
  const remark = (input || '').trim()
  if (!remark) {
    claimError.value = '请填写免拖原因'
    return
  }
  claimActing.value = av.id
  claimError.value = ''
  try {
    await markAccidentVehicleSelfLeft(id.value, av.id, remark)
    await loadOrder()
  } catch (e) {
    claimError.value = e.response?.data?.message || e.message || '免拖失败'
  } finally {
    claimActing.value = null
  }
}
```

修改 `openAbort()`：在函数开头插入未处理提示：

```javascript
function openAbort() {
  abortReason.value = ''
  abortError.value = ''
  if (unhandledCount.value > 0) {
    const ok = window.confirm(`仍有 ${unhandledCount.value} 辆事故车未处理，确认中止工单？`)
    if (!ok) return
  }
  abortVisible.value = true
}
```

- [ ] **Step 4: 样式**

在 `<style scoped>` 末尾追加：

```css
.claim-list {
  margin: 0;
  padding: 0;
  list-style: none;
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
}

.claim-item {
  display: flex;
  align-items: center;
  gap: 0.5rem;
  flex-wrap: wrap;
}

.claim-plate {
  font-weight: 600;
}

.claim-type {
  color: var(--text-secondary);
  font-size: 0.8rem;
}

.claim-owner {
  color: var(--text-secondary);
  font-size: 0.8rem;
}

.claim-actions {
  display: flex;
  align-items: center;
  gap: 0.35rem;
  margin-left: auto;
}

.claim-actions select {
  padding: 0.25rem 0.4rem;
  border: 1px solid var(--border-strong);
  border-radius: var(--radius);
  font-family: inherit;
  font-size: 0.8rem;
}
```

- [ ] **Step 5: 构建验证**

Run:

```powershell
Set-Location d:\cursorworkspace\frontend; npm run build 2>&1 | Select-Object -Last 6
```

Expected: `✓ built in` 且无 `error`。

- [ ] **Step 6: 提交**

```bash
git add frontend/src/api/dispatch.js frontend/src/views/dispatch/DispatchDetail.vue
git commit -m "feat(pc): 事故车认领看板与中止二次确认"
```

---

## Task 9: 端到端验收

**Files:** 无代码改动，仅验证。

**Interfaces:**
- Consumes: Task 1–8 全部产物

- [ ] **Step 1: 准备测试数据**

确认存在多事故车、多救援车的进行中工单（此前构造的 `RO202610280002` 即为 2 车 2 救援车）。若已被处理，用下面 SQL 重置：

```powershell
$env:MYSQL_PWD="minth@888"; & "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -h 127.0.0.1 -P 3306 -e "UPDATE vue_springboot_system.dispatch_accident_vehicle SET handle_assignment_id=NULL, handle_status='PENDING', claimed_at=NULL WHERE dispatch_order_id=19; UPDATE vue_springboot_system.dispatch_order SET status='DISPATCHED' WHERE id=19; UPDATE vue_springboot_system.dispatch_vehicle_assignment SET status='DISPATCHED', checked_in_at=NULL WHERE dispatch_order_id=19;"
```

- [ ] **Step 2: 验证未签到不可认领**

```
POST /api/mobile/rescuer/tasks/19/accident-vehicles/{avId}/claim
Authorization: Bearer <towdriver 登录 token>
```

Expected: `{"code":500,"message":"请先签到"}`。

- [ ] **Step 3: 签到后认领成功**

先签到（manually 模式带原因）：

```
POST /api/mobile/rescuer/tasks/19/checkin
{"mode":"MANUAL","remark":"现场定位异常","lng":120.75,"lat":30.75}
```

再认领 1 号事故车：

```
POST /api/mobile/rescuer/tasks/19/accident-vehicles/12/claim
```

Expected: `code=200`，`data.handleStatus="HANDLING"`，`data.handleAssignmentId` 非空。

- [ ] **Step 4: 验证独占**

用另一施救员（`parkingadmin` 绑定的 3 号车对应派车）登录，尝试认领同一辆：

```
POST /api/mobile/rescuer/tasks/19/accident-vehicles/12/claim
```

Expected: `message` 形如 `该事故车已被 粤B·救援02 认领：浙F765531`。

- [ ] **Step 5: 验证工单完成被拦截**

以 admin 调用：

```
POST /api/dispatch/19/complete
```

Expected: `message` 形如 `还有 2 辆事故车未处理：...`（或按当前终态统计的数量）。

- [ ] **Step 6: 验证入库置终态并解除拦截**

以认领人身份入库：

```
POST /api/mobile/rescuer/tasks/19/detain-in
{"plateNo":"浙F765531","parkingLotId":1}
```

查库确认：

```powershell
$env:MYSQL_PWD="minth@888"; & "C:\Program Files\MySQL\MySQL Server 8.4\bin\mysql.exe" -u root -h 127.0.0.1 -P 3306 -t -e "SELECT id, plate_no, handle_status, handle_assignment_id FROM vue_springboot_system.dispatch_accident_vehicle WHERE dispatch_order_id=19;"
```

Expected: 该车 `handle_status='DONE'`。

- [ ] **Step 7: 浏览器验证移动端三段式**

打开 `http://localhost:5174/`，以 `towdriver` 登录，进入该任务详情：

- 「我负责的」显示已认领的 1 辆
- 「待认领」显示另 1 辆并带「认领」按钮
- 「他人已处理」显示对方认领的车（含车牌）

截图留存。

- [ ] **Step 8: 浏览器验证 PC 看板**

打开 `http://localhost:5173/dispatches/19`，确认：

- 事故车认领看板显示每辆车状态、归属车辆/施救员
- 待认领行有「选择救援车辆」下拉与「指定」按钮
- 处理中行有「释放」按钮
- 点击「中止」且仍有未处理车辆时弹出确认框

截图留存。

- [ ] **Step 9: 回归验证**

Run:

```powershell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17'; Set-Location d:\cursorworkspace\backend; & ..\.tools\apache-maven\bin\mvn.cmd -q test
```

Expected: 全部通过。

Run:

```powershell
Set-Location d:\cursorworkspace\frontend; npm run build 2>&1 | Select-Object -Last 3
```

Expected: 构建成功。

- [ ] **Step 10: 提交验收记录**

若无代码改动，跳过提交；若验证中发现需微调，修复后单独提交并说明原因。

---

## 自审记录

**规格覆盖检查：**

| 规格章节 | 对应任务 |
|----------|----------|
| 数据模型 4 列 + 2 索引 | Task 1 |
| 状态机四态 | Task 1（默认值）+ Task 3（流转实现） |
| 移动端 4 端点 | Task 6 |
| PC 端 3 端点 | Task 6 |
| 权限 `rescuer:claim` | Task 1 |
| 响应字段 4+2 | Task 2（实体）+ Task 3（decorate） |
| 条件更新并发 | Task 2 + Task 3 |
| 写操作收紧（saveScene/detainIn/addMedia） | Task 4 |
| 释放规则四类 | Task 3（施救员/调度员）+ Task 5（退单/中止） |
| 完成条件（PC + 移动端） | Task 5 |
| 自动置终态（detainIn） | Task 4 |
| 移动端三段式 | Task 7 |
| PC 认领看板 | Task 8 |
| 迁移回填 | Task 1 |
| 单测 1–15 | Task 3（1–6, 9–12）+ Task 4（7,8,10,11）+ Task 5（12–15 中的 12,13,15） |
| 前端 DOM 验证 | Task 9 |

**已修正的一致性问题：**

1. `complete(orderId, rescuerId)` 原计划先调 `requireAllHandledBy` 再调 `requireAssignmentForRescuer`，会查两次派车；改为先取派车对象再复用。
2. `validateSceneVehicles` 原签名被 `saveScene` 与新校验共用；明确改为三参数版本并整体替换。
3. `forceRelease` SQL 追加 `handle_status='HANDLING'` 条件，避免对终态车辆误操作；`forceAssign` 追加 `handle_status IN ('PENDING','HANDLING')` —— 既要挡住终态（`DONE`/`SELF_LEFT`），又要允许调度员把「待认领」的车指定给某台救援车（设计文档「待认领可直接指定」）。
4. Task 4 的 `detainIn` 需要事故车 id，新增 `findAccidentVehicleByPlate` 复用既有车牌归一化工具 `PlateNos`。
5. Task 8 的 `unhandledCount` 依赖 `displayAccidentVehicles`，后者在旧数据（无 `handleStatus`）下会返回 `undefined` 状态，`unhandledCount` 因此会把旧数据算作未处理 —— 已在 `claimStatusLabel` 中兜底为「待认领」，且旧数据只在历史已结束工单出现，不影响中止确认。
6. 产品决策：**工单中止（`abort`）同样释放认领**，即对每个活跃派车调用 `claimService.releaseAllByAssignment`，全部认领回 `PENDING`。订单已终止后保留认领记录既无统计价值也无法复用，中止原因由 `abort_reason` 留痕。Task 5 的 `abort` 代码与设计文档「释放规则」表格均以此为准（原「中止不释放」的写法作废）。

**占位符扫描：** 无 TBD / TODO；所有代码步骤均含完整代码；所有命令均含预期输出。

**类型一致性：** `claimIfFree(orderId, accidentVehicleId, assignmentId)`、`release(id, assignmentId)`、`releaseAllByAssignment(orderId, assignmentId)`、`forceAssign(orderId, id, assignmentId)`、`forceRelease(orderId, id, remark)`、`updateHandleStatus(id, status, remark)`、`deleteByOrderAndAccidentVehicleIds(orderId, accidentVehicleIds)`、`countByOrderAndAccidentVehicle(orderId, accidentVehicleId)`、`countDamageByOrderAndAccidentVehicle(orderId, accidentVehicleId)` 在 Task 2 定义、Task 3/4 使用，签名一致。

**已核实的既有事实（避免计划踩空）：**

- `mybatis.configuration.map-underscore-to-camel-case=true` 已在本项目 `application.yml` 启用，实体驼峰字段可直接映射新增下划线列。
- 角色 id：`3=TOW_DRIVER`、`5=ADMIN`；当前 `permission` 表最大 id 为 `76`，因此新权限取 `77` 不冲突。
- `LoginResponse` 含 `permissions` 字段，Task 6 Step 5 的权限验证写法可用。
- `towdriver / admin123` 实测可登录，Task 9 的账号假设成立。
- `dispatch_scene_vehicle` 已有唯一键 `uk_order_accident_vehicle (dispatch_order_id, accident_vehicle_id)`，因此按事故车 id 集合删除不会破坏唯一性。
- `DispatchDetail.vue` 已导入 `reactive`，Task 8 新增 `claimSelection` 无需补 import。
