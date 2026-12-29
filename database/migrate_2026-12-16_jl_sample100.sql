-- Trial import: 100 jl_car rows into detained_vehicle.
-- Re-running removes the previous JL# sample and inserts again.
-- Does not update jl_car.

SET NAMES utf8mb4;
SET time_zone = '+08:00';

INSERT INTO parking_lot (name, code, status, remark)
SELECT '一号停车场', 'JL-01', 'ENABLED', '旧系统场地' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM parking_lot WHERE code = 'JL-01');
INSERT INTO parking_lot (name, code, status, remark)
SELECT '二号停车场', 'JL-02', 'ENABLED', '旧系统场地' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM parking_lot WHERE code = 'JL-02');
INSERT INTO parking_lot (name, code, status, remark)
SELECT '三号停车场', 'JL-03', 'ENABLED', '旧系统场地' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM parking_lot WHERE code = 'JL-03');

INSERT INTO parking_area (parking_lot_id, name, status)
SELECT l.id, a.name, 'ENABLED'
FROM parking_lot l
JOIN (
    SELECT '大型车区域' AS name
    UNION ALL SELECT 'A区'
    UNION ALL SELECT '普通区域'
) a
WHERE l.code IN ('JL-01', 'JL-02', 'JL-03')
  AND NOT EXISTS (
      SELECT 1 FROM parking_area p WHERE p.parking_lot_id = l.id AND p.name = a.name
  );

DELETE m FROM detain_media m
JOIN detained_vehicle v ON v.id = m.detain_id
WHERE v.remark LIKE 'JL#%';

DELETE FROM detained_vehicle WHERE remark LIKE 'JL#%';

DROP TEMPORARY TABLE IF EXISTS jl_sample;
CREATE TEMPORARY TABLE jl_sample (id INT PRIMARY KEY);

INSERT INTO jl_sample (id)
SELECT id FROM (
    SELECT id FROM jl_car
    WHERE status = 0 AND changdi = '一号停车场' AND CHAR_LENGTH(TRIM(chepaihao)) <= 20
    ORDER BY id DESC LIMIT 25
) t;
INSERT INTO jl_sample (id)
SELECT id FROM (
    SELECT id FROM jl_car
    WHERE status = 0 AND changdi = '二号停车场' AND CHAR_LENGTH(TRIM(chepaihao)) <= 20
    ORDER BY id DESC LIMIT 25
) t;
INSERT INTO jl_sample (id)
SELECT id FROM (
    SELECT id FROM jl_car
    WHERE status = 0 AND changdi = '三号停车场' AND CHAR_LENGTH(TRIM(chepaihao)) <= 20
    ORDER BY id DESC LIMIT 10
) t;
INSERT INTO jl_sample (id)
SELECT id FROM (
    SELECT id FROM jl_car
    WHERE status = 1 AND changdi = '一号停车场' AND CHAR_LENGTH(TRIM(chepaihao)) <= 20
    ORDER BY id DESC LIMIT 20
) t;
INSERT INTO jl_sample (id)
SELECT id FROM (
    SELECT id FROM jl_car
    WHERE status = 1 AND changdi = '二号停车场' AND CHAR_LENGTH(TRIM(chepaihao)) <= 20
    ORDER BY id DESC LIMIT 15
) t;
INSERT INTO jl_sample (id)
SELECT id FROM (
    SELECT id FROM jl_car
    WHERE status = 1 AND changdi = '三号停车场' AND CHAR_LENGTH(TRIM(chepaihao)) <= 20
    ORDER BY id DESC LIMIT 5
) t;

DROP TEMPORARY TABLE IF EXISTS jl_ready;
CREATE TEMPORARY TABLE jl_ready AS
SELECT
    c.id AS id,
    CASE
        WHEN TRIM(c.kouyano) = '' THEN CONCAT('KY-', c.id)
        WHEN (
            SELECT COUNT(*) FROM jl_car o WHERE o.kouyano = c.kouyano
        ) > 1
        OR EXISTS (SELECT 1 FROM detained_vehicle d WHERE d.detain_no = TRIM(c.kouyano))
        THEN CONCAT(TRIM(c.kouyano), '-', c.id)
        ELSE TRIM(c.kouyano)
    END AS detain_no,
    CASE
        WHEN (
            SELECT COUNT(*) FROM jl_car o WHERE o.bianhao = c.bianhao
        ) > 1
        OR EXISTS (SELECT 1 FROM detained_vehicle d WHERE d.entry_no = TRIM(c.bianhao))
        THEN CONCAT(TRIM(c.bianhao), '-', c.id)
        ELSE TRIM(c.bianhao)
    END AS entry_no,
    CASE WHEN TRIM(c.chepaihao) = '' THEN '无牌' ELSE TRIM(c.chepaihao) END AS plate_no,
    NULLIF(TRIM(c.leixing), '') AS vehicle_type,
    NULLIF(TRIM(c.xinghao), '') AS brand_model,
    NULLIF(TRIM(c.yanse), '') AS vehicle_color,
    CASE WHEN TRIM(c.licheng) IN ('', '0') THEN NULL ELSE TRIM(c.licheng) END AS mileage,
    NULLIF(TRIM(c.zhuangbei), '') AS important_equipment,
    CASE TRIM(c.yaoshi)
        WHEN '' THEN NULL
        WHEN '有' THEN 'YES'
        WHEN '无' THEN 'NO'
        ELSE TRIM(c.yaoshi)
    END AS has_key,
    IF(c.keyno = 0, NULL, CAST(c.keyno AS CHAR)) AS key_no,
    l.id AS parking_lot_id,
    pa.id AS parking_area_id,
    NULLIF(TRIM(c.chewei), '') AS stall_no,
    CASE
        WHEN TRIM(c.quyu) = '' OR c.quyu IN ('大型车区域', 'A区', '普通区域') THEN NULL
        ELSE TRIM(c.quyu)
    END AS source_area,
    NULLIF(TRIM(c.bumen), '') AS detain_dept,
    NULLIF(TRIM(c.shijiuren), '') AS rescuer_name,
    CASE TRIM(c.yuanyin)
        WHEN '' THEN NULL
        WHEN '事故' THEN 'ACCIDENT'
        WHEN '违法' THEN 'ILLEGAL'
        WHEN '救援' THEN 'RESCUE'
        ELSE TRIM(c.yuanyin)
    END AS rescue_reason,
    NULLIF(TRIM(c.fangshi), '') AS rescue_method,
    IF(c.shijiutime > 0, FROM_UNIXTIME(c.shijiutime), NULL) AS rescue_time,
    NULLIF(TRIM(c.didian), '') AS rescue_address,
    CASE c.status WHEN 0 THEN 'IN_YARD' WHEN 1 THEN 'OUT' WHEN 2 THEN 'CLEARED' END AS status,
    FROM_UNIXTIME(c.addtime) AS in_time,
    IF(c.chuchangtime > 0, FROM_UNIXTIME(c.chuchangtime), NULL) AS out_time,
    IF(c.qinglitime > 0, FROM_UNIXTIME(c.qinglitime), NULL) AS cleared_at,
    NULLIF(TRIM(c.jingbanren), '') AS operator_in_name,
    IF(c.chuchangtime > 0, NULLIF(TRIM(c.jingbanren), ''), NULL) AS operator_out_name,
    CASE
        WHEN TRIM(c.beizhu) = '' THEN CONCAT('JL#', c.id)
        ELSE CONCAT('JL#', c.id, ' ', LEFT(TRIM(c.beizhu), 180))
    END AS remark,
    FROM_UNIXTIME(c.addtime) AS create_time
FROM jl_car c
JOIN jl_sample s ON s.id = c.id
JOIN parking_lot l ON l.code = CASE
    WHEN c.changdi IN ('一号停车场', '1号停车场', '1') THEN 'JL-01'
    WHEN c.changdi = '二号停车场' THEN 'JL-02'
    WHEN c.changdi = '三号停车场' THEN 'JL-03'
END
LEFT JOIN parking_area pa
    ON pa.parking_lot_id = l.id
   AND pa.name = c.quyu
   AND c.quyu IN ('大型车区域', 'A区', '普通区域')
ORDER BY c.id;

INSERT INTO detained_vehicle (
    id, detain_no, entry_no, plate_no, vehicle_type, brand_model, vehicle_color,
    mileage, important_equipment, has_key, key_no, parking_lot_id, parking_area_id,
    stall_no, source_area, detain_dept, rescuer_name, rescue_reason, rescue_method,
    rescue_time, rescue_address, status, in_time, out_time, cleared_at,
    operator_in_name, operator_out_name, remark, create_time
)
SELECT
    id, detain_no, entry_no, plate_no, vehicle_type, brand_model, vehicle_color,
    mileage, important_equipment, has_key, key_no, parking_lot_id, parking_area_id,
    stall_no, source_area, detain_dept, rescuer_name, rescue_reason, rescue_method,
    rescue_time, rescue_address, status, in_time, out_time, cleared_at,
    operator_in_name, operator_out_name, remark, create_time
FROM jl_ready
ORDER BY in_time, detain_no;

INSERT INTO detain_media (detain_id, biz_type, file_path, sort_order)
SELECT v.id, 'SCENE',
       REGEXP_REPLACE(TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(c.xianchangpic, ',', n.n), ',', -1)), '^/uploads/', ''),
       n.n - 1
FROM detained_vehicle v
JOIN jl_car c ON SUBSTRING_INDEX(v.remark, ' ', 1) = CONCAT('JL#', c.id)
JOIN (SELECT 1 AS n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4) n
    ON c.xianchangpic <> ''
   AND n.n <= 1 + LENGTH(c.xianchangpic) - LENGTH(REPLACE(c.xianchangpic, ',', ''))
WHERE v.remark LIKE 'JL#%'
  AND TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(c.xianchangpic, ',', n.n), ',', -1)) <> '';

INSERT INTO detain_media (detain_id, biz_type, file_path, sort_order)
SELECT v.id, 'PARK',
       REGEXP_REPLACE(TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(c.rukupic, ',', n.n), ',', -1)), '^/uploads/', ''),
       n.n - 1
FROM detained_vehicle v
JOIN jl_car c ON SUBSTRING_INDEX(v.remark, ' ', 1) = CONCAT('JL#', c.id)
JOIN (SELECT 1 AS n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4) n
    ON c.rukupic <> ''
   AND n.n <= 1 + LENGTH(c.rukupic) - LENGTH(REPLACE(c.rukupic, ',', ''))
WHERE v.remark LIKE 'JL#%'
  AND TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(c.rukupic, ',', n.n), ',', -1)) <> '';

INSERT INTO detain_media (detain_id, biz_type, file_path, sort_order)
SELECT v.id, 'OUT',
       REGEXP_REPLACE(TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(c.chukupic, ',', n.n), ',', -1)), '^/uploads/', ''),
       n.n - 1
FROM detained_vehicle v
JOIN jl_car c ON SUBSTRING_INDEX(v.remark, ' ', 1) = CONCAT('JL#', c.id)
JOIN (SELECT 1 AS n UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4) n
    ON c.chukupic <> ''
   AND n.n <= 1 + LENGTH(c.chukupic) - LENGTH(REPLACE(c.chukupic, ',', ''))
WHERE v.remark LIKE 'JL#%'
  AND TRIM(SUBSTRING_INDEX(SUBSTRING_INDEX(c.chukupic, ',', n.n), ',', -1)) <> '';
