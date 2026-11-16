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