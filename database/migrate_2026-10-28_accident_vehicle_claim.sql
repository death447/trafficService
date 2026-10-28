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
-- 注：MySQL 不允许 UPDATE 目标表的同时在子查询中 SELECT 同表(ERROR 1093)，
--     故用派生表 JOIN 表达「该工单只有 1 辆事故车」，语义与原相关子查询 COUNT(*)=1 一致。
UPDATE `dispatch_accident_vehicle` a
  JOIN `dispatch_order` o ON o.id = a.dispatch_order_id
  JOIN (SELECT dispatch_order_id, MIN(id) AS aid
          FROM `dispatch_vehicle_assignment`
         WHERE status IN ('DISPATCHED','ACCEPTED')
         GROUP BY dispatch_order_id) x ON x.dispatch_order_id = o.id
  JOIN (SELECT dispatch_order_id
          FROM `dispatch_accident_vehicle`
         GROUP BY dispatch_order_id
        HAVING COUNT(*) = 1) single_av ON single_av.dispatch_order_id = a.dispatch_order_id
   SET a.handle_assignment_id = x.aid,
       a.handle_status = 'HANDLING',
       a.claimed_at = NOW()
 WHERE o.status IN ('DISPATCHED','ACCEPTED')
   AND a.handle_status = 'PENDING'
   AND a.handle_assignment_id IS NULL;

-- 权限：事故车认领
INSERT IGNORE INTO `permission`
  (`id`, `permission_name`, `permission_code`, `permission_type`, `parent_id`, `sort_order`)
VALUES (77, '事故车认领', 'rescuer:claim', 'BUTTON', 53, 10);

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, 77 FROM `role` r
 WHERE r.role_code IN ('TOW_DRIVER','ADMIN')
   AND NOT EXISTS (SELECT 1 FROM `role_permission` rp
                    WHERE rp.role_id = r.id AND rp.permission_id = 77);
