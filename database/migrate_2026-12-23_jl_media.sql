-- 把旧车辆照片路径迁入 detain_media。只写路径，不复制图片文件。
-- 可重复执行：相同车辆、类型、路径会跳过。

SET NAMES utf8mb4;
USE vue_springboot_system;

INSERT INTO detain_media (detain_id, biz_type, file_path, sort_order)
SELECT v.id, 'SCENE',
       REGEXP_REPLACE(TRIM(c.xianchangpic), '^/uploads/', ''),
       0
FROM detained_vehicle v
JOIN jljy.jl_car c
  ON c.id = CAST(SUBSTRING_INDEX(SUBSTRING(v.remark, 4), ' ', 1) AS UNSIGNED)
WHERE v.remark LIKE 'JL#%'
  AND TRIM(c.xianchangpic) <> ''
  AND NOT EXISTS (
      SELECT 1 FROM detain_media m
      WHERE m.detain_id = v.id
        AND m.biz_type = 'SCENE'
        AND m.file_path = REGEXP_REPLACE(TRIM(c.xianchangpic), '^/uploads/', '')
  );

INSERT INTO detain_media (detain_id, biz_type, file_path, sort_order)
SELECT v.id, 'PARK',
       REGEXP_REPLACE(TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(c.rukupic, ',', n.n), ',', -1)), '^/uploads/', ''),
       n.n - 1
FROM detained_vehicle v
JOIN jljy.jl_car c
  ON c.id = CAST(SUBSTRING_INDEX(SUBSTRING(v.remark, 4), ' ', 1) AS UNSIGNED)
JOIN (
    SELECT 1 AS n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4
) n
  ON c.rukupic <> ''
 AND n.n <= 1 + LENGTH(c.rukupic) - LENGTH(REPLACE(c.rukupic, ',', ''))
WHERE v.remark LIKE 'JL#%'
  AND TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(c.rukupic, ',', n.n), ',', -1)) <> ''
  AND NOT EXISTS (
      SELECT 1 FROM detain_media m
      WHERE m.detain_id = v.id
        AND m.biz_type = 'PARK'
        AND m.file_path = REGEXP_REPLACE(TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(c.rukupic, ',', n.n), ',', -1)), '^/uploads/', '')
  );

INSERT INTO detain_media (detain_id, biz_type, file_path, sort_order)
SELECT v.id, 'OUT',
       REGEXP_REPLACE(TRIM(c.chukupic), '^/uploads/', ''),
       0
FROM detained_vehicle v
JOIN jljy.jl_car c
  ON c.id = CAST(SUBSTRING_INDEX(SUBSTRING(v.remark, 4), ' ', 1) AS UNSIGNED)
WHERE v.remark LIKE 'JL#%'
  AND TRIM(c.chukupic) <> ''
  AND NOT EXISTS (
      SELECT 1 FROM detain_media m
      WHERE m.detain_id = v.id
        AND m.biz_type = 'OUT'
        AND m.file_path = REGEXP_REPLACE(TRIM(c.chukupic), '^/uploads/', '')
  );
