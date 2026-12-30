-- 入库吊牌自动打印：记录是否已打印。
-- 可重复执行。已有入库单先记为已打印，避免一次打出全部历史吊牌。

SET NAMES utf8mb4;
USE vue_springboot_system;

SET @col_exists := (
    SELECT COUNT(*)
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'detained_vehicle'
      AND COLUMN_NAME = 'hangtag_printed'
);

SET @sql := IF(
    @col_exists = 0,
    'ALTER TABLE `detained_vehicle` ADD COLUMN `hangtag_printed` TINYINT(1) NOT NULL DEFAULT 0 COMMENT ''吊牌是否已打印 0未打印 1已打印'' AFTER `remark`',
    'SELECT 1'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @sql := IF(
    @col_exists = 0,
    'UPDATE `detained_vehicle` SET `hangtag_printed` = 1 WHERE `hangtag_printed` = 0',
    'SELECT 1'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @idx_exists := (
    SELECT COUNT(*)
    FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'detained_vehicle'
      AND INDEX_NAME = 'idx_hangtag_printed'
);

SET @sql := IF(
    @idx_exists = 0,
    'ALTER TABLE `detained_vehicle` ADD KEY `idx_hangtag_printed` (`hangtag_printed`, `status`, `id`)',
    'SELECT 1'
);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
