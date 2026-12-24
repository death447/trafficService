-- 入库下拉直接读 jl_config、jl_pinpai，不在 sys_dict_item 里再复制一份。
-- 本脚本只清掉此前误复制的字典项。停放区域仍写在 parking_area，因为旧库没有单独的区域表，名称来自 jl_car.quyu。

DELETE FROM `sys_dict_item` WHERE `dict_type` = 'VEHICLE_BRAND';

DELETE FROM `sys_dict_item`
WHERE `dict_type` = 'VEHICLE_TYPE'
  AND `name` IN (
    '电动车', '蓝牌小货车', '叉车', '吊车', '小货车', '三轮车', '电三轮车', '拖拉机',
    '二轮摩托车', '垃圾车', '电动三轮车', '二轮童车', '手推车', '电三轮', '三轮椅',
    '童车', '轮椅车', '小客车', '四轮电动车', '蓝牌面包车', '三轮', '铲车'
  );

DELETE FROM `sys_dict_item` WHERE `dict_type` = 'VEHICLE_COLOR' AND `name` = '粉色';

DELETE FROM `sys_dict_item`
WHERE `dict_type` = 'RESCUE_METHOD'
  AND `name` IN ('其他', '开到场', '大拖', '金通双吊', '金通地拖加拖车');

INSERT INTO `parking_area` (`parking_lot_id`, `name`, `status`)
SELECT l.id, a.name, 'ENABLED'
FROM `parking_lot` l
JOIN (
  SELECT '一大队' name UNION ALL
  SELECT '二大队' UNION ALL
  SELECT '三大队' UNION ALL
  SELECT '四大队' UNION ALL
  SELECT '七大队' UNION ALL
  SELECT '八大队'
) a
WHERE l.name IN ('一号停车场', '二号停车场', '三号停车场')
  AND NOT EXISTS (
    SELECT 1 FROM `parking_area` p WHERE p.parking_lot_id = l.id AND p.name = a.name
  );
