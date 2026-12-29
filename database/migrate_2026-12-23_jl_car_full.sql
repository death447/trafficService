-- 把 jljy.jl_car 全量迁入本系统 detained_vehicle。
-- 不修改 jl_car。可重复执行：已按 JL#旧id 导入的车辆会跳过。
-- 不导入照片。

SET NAMES utf8mb4;
SET time_zone = '+08:00';

USE vue_springboot_system;

DROP TEMPORARY TABLE IF EXISTS tmp_dup_kouyano;
CREATE TEMPORARY TABLE tmp_dup_kouyano (
    kouyano VARCHAR(30) NOT NULL PRIMARY KEY
);
INSERT INTO tmp_dup_kouyano (kouyano)
SELECT kouyano
FROM jljy.jl_car
GROUP BY kouyano
HAVING COUNT(*) > 1;

DROP TEMPORARY TABLE IF EXISTS tmp_dup_bianhao;
CREATE TEMPORARY TABLE tmp_dup_bianhao (
    bianhao VARCHAR(50) NOT NULL PRIMARY KEY
);
INSERT INTO tmp_dup_bianhao (bianhao)
SELECT bianhao
FROM jljy.jl_car
GROUP BY bianhao
HAVING COUNT(*) > 1;

INSERT INTO detained_vehicle (
    id, detain_no, entry_no, plate_no, vehicle_type, brand_model, vehicle_color,
    mileage, important_equipment, has_key, key_no, parking_lot_id, parking_area_id,
    stall_no, source_area, detain_dept, rescuer_name, rescue_reason, rescue_method,
    rescue_time, rescue_address, status, in_time, out_time, cleared_at,
    operator_in_name, operator_out_name, remark, create_time
)
SELECT
    c.id,
    CASE
        WHEN TRIM(c.kouyano) = '' THEN CONCAT('KY-', c.id)
        WHEN dk.kouyano IS NOT NULL THEN CONCAT(TRIM(c.kouyano), '-', c.id)
        ELSE TRIM(c.kouyano)
    END AS detain_no,
    CASE
        WHEN db.bianhao IS NOT NULL THEN CONCAT(TRIM(c.bianhao), '-', c.id)
        ELSE TRIM(c.bianhao)
    END AS entry_no,
    CASE
        WHEN TRIM(c.chepaihao) = '' THEN '无'
        ELSE LEFT(TRIM(c.chepaihao), 20)
    END AS plate_no,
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
    NULLIF(TRIM(c.quyu), '') AS source_area,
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
    LEFT(CONCAT(
        'JL#', c.id,
        IF(CHAR_LENGTH(TRIM(c.chepaihao)) > 20, CONCAT(' 原车牌:', TRIM(c.chepaihao)), ''),
        IF(TRIM(c.beizhu) = '', '', CONCAT(' ', TRIM(c.beizhu)))
    ), 200) AS remark,
    FROM_UNIXTIME(c.addtime) AS create_time
FROM jljy.jl_car c
JOIN parking_lot l ON l.code = CASE
    WHEN c.changdi IN ('一号停车场', '1号停车场', '1') THEN 'JL-01'
    WHEN c.changdi = '二号停车场' THEN 'JL-02'
    WHEN c.changdi = '三号停车场' THEN 'JL-03'
END
LEFT JOIN parking_area pa
    ON pa.parking_lot_id = l.id
   AND pa.name = TRIM(c.quyu)
LEFT JOIN tmp_dup_kouyano dk ON dk.kouyano = c.kouyano
LEFT JOIN tmp_dup_bianhao db ON db.bianhao = c.bianhao
WHERE NOT EXISTS (
    SELECT 1 FROM detained_vehicle d
    WHERE d.remark = CONCAT('JL#', c.id)
       OR d.remark LIKE CONCAT('JL#', c.id, ' %')
)
ORDER BY c.id;

SET @next_id := (
    SELECT GREATEST(100000, IFNULL(MAX(id), 0) + 1)
    FROM detained_vehicle
);
SET @alter_sql := CONCAT('ALTER TABLE detained_vehicle AUTO_INCREMENT = ', @next_id);
PREPARE alter_stmt FROM @alter_sql;
EXECUTE alter_stmt;
DEALLOCATE PREPARE alter_stmt;
