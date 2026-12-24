-- 入库出库兼容旧停车场：钥匙编号、原区域、经办人姓名、删除权限和字典。
ALTER TABLE `detained_vehicle`
  ADD COLUMN `key_no` VARCHAR(32) NULL COMMENT '钥匙编号' AFTER `has_key`,
  ADD COLUMN `source_area` VARCHAR(100) NULL COMMENT '原区域，旧系统区域原文' AFTER `stall_no`,
  ADD COLUMN `operator_in_name` VARCHAR(50) NULL COMMENT '入库经办人姓名' AFTER `operator_in_id`,
  ADD COLUMN `operator_out_name` VARCHAR(50) NULL COMMENT '出库经办人姓名' AFTER `operator_out_id`;

INSERT INTO `permission` (`id`, `permission_name`, `permission_code`, `permission_type`, `parent_id`, `sort_order`)
SELECT 80, '扣留删除', 'detain:delete', 'BUTTON', 46, 7 FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `permission` WHERE `id` = 80 OR `permission_code` = 'detain:delete');

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT 5, id FROM `permission` WHERE `permission_code` = 'detain:delete'
AND NOT EXISTS (
  SELECT 1 FROM `role_permission` rp
  JOIN `permission` p ON p.id = rp.permission_id
  WHERE rp.role_id = 5 AND p.permission_code = 'detain:delete'
);

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT 4, id FROM `permission` WHERE `permission_code` = 'detain:delete'
AND NOT EXISTS (
  SELECT 1 FROM `role_permission` rp
  JOIN `permission` p ON p.id = rp.permission_id
  WHERE rp.role_id = 4 AND p.permission_code = 'detain:delete'
);

INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'RESCUE_METHOD', '清障', 10, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'RESCUE_METHOD' AND `name` = '清障');
INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'RESCUE_METHOD', '装到场', 11, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'RESCUE_METHOD' AND `name` = '装到场');
INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'RESCUE_METHOD', '吊拖', 12, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'RESCUE_METHOD' AND `name` = '吊拖');
INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'RESCUE_METHOD', '金通吊拖', 13, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'RESCUE_METHOD' AND `name` = '金通吊拖');
INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'RESCUE_METHOD', '金通大拖', 14, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'RESCUE_METHOD' AND `name` = '金通大拖');

INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'DETAIN_DEPT', '一大队', 10, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'DETAIN_DEPT' AND `name` = '一大队');
INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'DETAIN_DEPT', '二大队', 11, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'DETAIN_DEPT' AND `name` = '二大队');
INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'DETAIN_DEPT', '三大队', 12, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'DETAIN_DEPT' AND `name` = '三大队');
INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'DETAIN_DEPT', '八大队', 13, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'DETAIN_DEPT' AND `name` = '八大队');
INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'DETAIN_DEPT', '四大队', 14, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'DETAIN_DEPT' AND `name` = '四大队');
INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT 'DETAIN_DEPT', '七大队', 15, 'ENABLED' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `sys_dict_item` WHERE `dict_type` = 'DETAIN_DEPT' AND `name` = '七大队');

INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`)
SELECT t.dict_type, t.name, t.sort_order, 'ENABLED' FROM (
  SELECT 'VEHICLE_TYPE' dict_type, '二轮电动车' name, 1 sort_order UNION ALL
  SELECT 'VEHICLE_TYPE', '轿车', 2 UNION ALL
  SELECT 'VEHICLE_TYPE', '二轮摩托', 3 UNION ALL
  SELECT 'VEHICLE_TYPE', '三轮电动车', 4 UNION ALL
  SELECT 'VEHICLE_TYPE', '面包车', 5 UNION ALL
  SELECT 'VEHICLE_TYPE', '越野车', 6 UNION ALL
  SELECT 'VEHICLE_TYPE', '自行车', 7 UNION ALL
  SELECT 'VEHICLE_TYPE', '蓝牌大货车', 8 UNION ALL
  SELECT 'VEHICLE_TYPE', '厢式货车', 9 UNION ALL
  SELECT 'VEHICLE_TYPE', '三轮机动车', 10 UNION ALL
  SELECT 'VEHICLE_TYPE', '黄牌大货车', 11 UNION ALL
  SELECT 'VEHICLE_TYPE', '大客车', 12 UNION ALL
  SELECT 'VEHICLE_TYPE', '半挂货车', 13 UNION ALL
  SELECT 'VEHICLE_TYPE', '房车', 14 UNION ALL
  SELECT 'VEHICLE_TYPE', '人力三轮车', 15 UNION ALL
  SELECT 'VEHICLE_TYPE', '残疾车', 16 UNION ALL
  SELECT 'VEHICLE_TYPE', '其他', 17 UNION ALL
  SELECT 'VEHICLE_COLOR', '黑色', 1 UNION ALL
  SELECT 'VEHICLE_COLOR', '白色', 2 UNION ALL
  SELECT 'VEHICLE_COLOR', '灰色', 3 UNION ALL
  SELECT 'VEHICLE_COLOR', '蓝色', 4 UNION ALL
  SELECT 'VEHICLE_COLOR', '红色', 5 UNION ALL
  SELECT 'VEHICLE_COLOR', '绿色', 6 UNION ALL
  SELECT 'VEHICLE_COLOR', '棕色', 7 UNION ALL
  SELECT 'VEHICLE_COLOR', '橙色', 8 UNION ALL
  SELECT 'VEHICLE_COLOR', '黄色', 9 UNION ALL
  SELECT 'VEHICLE_COLOR', '其他', 10
) t
WHERE NOT EXISTS (
  SELECT 1 FROM `sys_dict_item` d WHERE d.dict_type = t.dict_type AND d.name = t.name
);
