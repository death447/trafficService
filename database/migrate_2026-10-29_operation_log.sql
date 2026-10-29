-- 操作日志（2026-10-29）
USE vue_springboot_system;

CREATE TABLE IF NOT EXISTS `sys_oper_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `module` VARCHAR(50) NOT NULL COMMENT '模块名',
  `action` VARCHAR(50) NOT NULL COMMENT '操作名',
  `biz_type` VARCHAR(50) DEFAULT NULL COMMENT '业务类型',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务主键',
  `biz_no` VARCHAR(64) DEFAULT NULL COMMENT '业务单号',
  `operator_id` BIGINT DEFAULT NULL COMMENT '操作人 id',
  `operator_name` VARCHAR(50) DEFAULT NULL COMMENT '操作人账号快照',
  `operator_real_name` VARCHAR(50) DEFAULT NULL COMMENT '操作人姓名快照',
  `operator_type` VARCHAR(20) DEFAULT NULL COMMENT 'PC/MOBILE',
  `request_method` VARCHAR(10) DEFAULT NULL,
  `request_url` VARCHAR(300) DEFAULT NULL,
  `class_method` VARCHAR(200) DEFAULT NULL,
  `request_params` TEXT COMMENT '入参 JSON（脱敏、截断）',
  `response_body` MEDIUMTEXT COMMENT '响应 JSON（脱敏、截断）',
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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作日志';

-- 权限：操作日志菜单 + 查询按钮
INSERT IGNORE INTO `permission`
  (`id`, `permission_name`, `permission_code`, `permission_type`, `parent_id`, `sort_order`)
VALUES (78, '操作日志', 'log:manage', 'MODULE', 0, 16),
       (79, '日志查询', 'log:query', 'BUTTON', 78, 1);

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
  FROM `role` r
  JOIN `permission` p ON p.permission_code IN ('log:manage', 'log:query')
 WHERE r.role_code = 'ADMIN'
   AND NOT EXISTS (SELECT 1 FROM `role_permission` rp
                    WHERE rp.role_id = r.id AND rp.permission_id = p.id);
