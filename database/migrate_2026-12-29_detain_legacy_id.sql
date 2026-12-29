-- 把已导入车辆的主键改回旧系统 jl_car.id。
-- 新系统入库从 100000 起编。不修改 jl_car。
-- 可重复执行：已经对齐的库只校正自增值。

SET NAMES utf8mb4;
SET time_zone = '+08:00';

USE vue_springboot_system;

DROP TEMPORARY TABLE IF EXISTS id_guard;
CREATE TEMPORARY TABLE id_guard (
    ok TINYINT NOT NULL,
    CONSTRAINT chk_id_guard CHECK (ok = 1)
);

INSERT INTO id_guard (ok)
SELECT IF(COUNT(*) = 0, 1, 0)
FROM detained_vehicle
WHERE remark LIKE 'JL#%'
  AND remark NOT REGEXP '^JL#[0-9]+';

INSERT INTO id_guard (ok)
SELECT IF(COUNT(*) = COUNT(DISTINCT CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(remark, ' ', 1), 'JL#', -1) AS UNSIGNED)), 1, 0)
FROM detained_vehicle
WHERE remark LIKE 'JL#%';

INSERT INTO id_guard (ok)
SELECT IF(COUNT(*) = 0, 1, 0)
FROM detained_vehicle
WHERE remark LIKE 'JL#%'
  AND CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(remark, ' ', 1), 'JL#', -1) AS UNSIGNED) >= 100000;

INSERT INTO id_guard (ok)
SELECT IF(COUNT(*) = 0, 1, 0)
FROM detained_vehicle
WHERE id >= 10000000;

SET @pending := (
    SELECT COUNT(*)
    FROM detained_vehicle
    WHERE remark LIKE 'JL#%'
      AND id <> CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(remark, ' ', 1), 'JL#', -1) AS UNSIGNED)
);

SET @new_pending := (
    SELECT COUNT(*)
    FROM detained_vehicle
    WHERE (remark IS NULL OR remark NOT LIKE 'JL#%')
      AND id < 100000
);

DROP TEMPORARY TABLE IF EXISTS id_map;
CREATE TEMPORARY TABLE id_map (
    old_pk BIGINT NOT NULL PRIMARY KEY,
    new_pk BIGINT NOT NULL UNIQUE
);

INSERT INTO id_map (old_pk, new_pk)
SELECT id,
       CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(remark, ' ', 1), 'JL#', -1) AS UNSIGNED)
FROM detained_vehicle
WHERE remark LIKE 'JL#%'
  AND (@pending > 0 OR @new_pending > 0);

SET @next_new := 99999;
INSERT INTO id_map (old_pk, new_pk)
SELECT id, (@next_new := @next_new + 1)
FROM detained_vehicle
WHERE (remark IS NULL OR remark NOT LIKE 'JL#%')
  AND id < 100000
  AND (@pending > 0 OR @new_pending > 0)
ORDER BY id;

INSERT INTO id_map (old_pk, new_pk)
SELECT id, id
FROM detained_vehicle
WHERE (remark IS NULL OR remark NOT LIKE 'JL#%')
  AND id >= 100000
  AND (@pending > 0 OR @new_pending > 0);

INSERT INTO id_guard (ok)
SELECT IF(COUNT(*) = COUNT(DISTINCT new_pk), 1, 0)
FROM id_map;

UPDATE detained_vehicle
SET id = id + 10000000
WHERE @pending > 0 OR @new_pending > 0;

UPDATE detain_media
SET detain_id = detain_id + 10000000
WHERE @pending > 0 OR @new_pending > 0;

UPDATE sys_oper_log log
JOIN id_map m ON log.biz_id = m.old_pk
SET log.biz_id = log.biz_id + 10000000
WHERE (@pending > 0 OR @new_pending > 0)
  AND log.biz_type = 'detained_vehicle';

UPDATE detained_vehicle v
JOIN id_map m ON v.id = m.old_pk + 10000000
SET v.id = m.new_pk;

UPDATE detain_media media
JOIN id_map m ON media.detain_id = m.old_pk + 10000000
SET media.detain_id = m.new_pk;

UPDATE sys_oper_log log
JOIN id_map m ON log.biz_id = m.old_pk + 10000000
SET log.biz_id = m.new_pk
WHERE log.biz_type = 'detained_vehicle';

INSERT INTO id_guard (ok)
SELECT IF(COUNT(*) = 0, 1, 0)
FROM detained_vehicle
WHERE id >= 10000000;

INSERT INTO id_guard (ok)
SELECT IF(COUNT(*) = 0, 1, 0)
FROM detained_vehicle
WHERE remark LIKE 'JL#%'
  AND id <> CAST(SUBSTRING_INDEX(SUBSTRING_INDEX(remark, ' ', 1), 'JL#', -1) AS UNSIGNED);

INSERT INTO id_guard (ok)
SELECT IF(COUNT(*) = 0, 1, 0)
FROM detain_media media
LEFT JOIN detained_vehicle v ON v.id = media.detain_id
WHERE v.id IS NULL;

SET @next_id := (
    SELECT GREATEST(100000, IFNULL(MAX(id), 0) + 1)
    FROM detained_vehicle
);
SET @alter_sql := CONCAT('ALTER TABLE detained_vehicle AUTO_INCREMENT = ', @next_id);
PREPARE alter_stmt FROM @alter_sql;
EXECUTE alter_stmt;
DEALLOCATE PREPARE alter_stmt;
