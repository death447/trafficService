-- 只插入角色、权限及其关联。不插入用户。
USE vue_springboot_system;

INSERT INTO `role` (`role_name`, `role_code`, `description`) VALUES
('交警', 'TRAFFIC_POLICE', '负责事故处理'),
('调度员', 'DISPATCHER', '负责派单管理、资源调度、任务分配'),
('拖车施救员', 'TOW_DRIVER', '负责执行救援任务'),
('停车场管理员', 'PARKING_ADMIN', '负责停车场管理'),
('系统管理员', 'ADMIN', '系统管理，含用户角色权限管理');

INSERT INTO `permission` (`id`, `permission_name`, `permission_code`, `permission_type`, `parent_id`, `sort_order`) VALUES
(1, '用户管理', 'user:manage', 'MODULE', 0, 1),
(2, '用户查询', 'user:query', 'BUTTON', 1, 1),
(3, '用户新增', 'user:add', 'BUTTON', 1, 2),
(4, '用户编辑', 'user:edit', 'BUTTON', 1, 3),
(5, '用户删除', 'user:delete', 'BUTTON', 1, 4),
(6, '角色管理', 'role:manage', 'MODULE', 0, 2),
(7, '角色查询', 'role:query', 'BUTTON', 6, 1),
(8, '角色新增', 'role:add', 'BUTTON', 6, 2),
(9, '角色编辑', 'role:edit', 'BUTTON', 6, 3),
(10, '角色删除', 'role:delete', 'BUTTON', 6, 4),
(11, '权限管理', 'permission:manage', 'MODULE', 0, 3),
(12, '权限查询', 'permission:query', 'BUTTON', 11, 1),
(13, '权限新增', 'permission:add', 'BUTTON', 11, 2),
(14, '权限编辑', 'permission:edit', 'BUTTON', 11, 3),
(15, '权限删除', 'permission:delete', 'BUTTON', 11, 4),
(16, '派单管理', 'dispatch:manage', 'MODULE', 0, 4),
(17, '事故处理', 'accident:manage', 'MODULE', 0, 5),
(18, '救援执行', 'rescue:manage', 'MODULE', 0, 6),
(19, '停车场管理', 'parking:manage', 'MODULE', 0, 7),
(20, '工单查询', 'dispatch:query', 'BUTTON', 16, 1),
(21, '工单新增', 'dispatch:add', 'BUTTON', 16, 2),
(22, '工单编辑', 'dispatch:edit', 'BUTTON', 16, 3),
(23, '工单派单', 'dispatch:dispatch', 'BUTTON', 16, 4),
(24, '工单完成', 'dispatch:complete', 'BUTTON', 16, 5),
(25, '工单中止', 'dispatch:abort', 'BUTTON', 16, 6),
(26, '施救车辆', 'vehicle:manage', 'MODULE', 0, 8),
(27, '车辆查询', 'vehicle:query', 'BUTTON', 26, 1),
(28, '车辆新增', 'vehicle:add', 'BUTTON', 26, 2),
(29, '车辆编辑', 'vehicle:edit', 'BUTTON', 26, 3),
(30, '车辆删除', 'vehicle:delete', 'BUTTON', 26, 4),
(31, '片区管理', 'district:manage', 'MODULE', 0, 9),
(32, '片区查询', 'district:query', 'BUTTON', 31, 1),
(33, '片区新增', 'district:add', 'BUTTON', 31, 2),
(34, '片区编辑', 'district:edit', 'BUTTON', 31, 3),
(35, '片区删除', 'district:delete', 'BUTTON', 31, 4),
(36, '片区解析', 'district:resolve', 'BUTTON', 31, 5),
(37, '排班管理', 'schedule:manage', 'MODULE', 0, 10),
(38, '排班查询', 'schedule:query', 'BUTTON', 37, 1),
(39, '排班新增', 'schedule:add', 'BUTTON', 37, 2),
(40, '排班编辑', 'schedule:edit', 'BUTTON', 37, 3),
(41, '排班删除', 'schedule:delete', 'BUTTON', 37, 4),
(42, '停车场查询', 'parking:query', 'BUTTON', 19, 1),
(43, '停车场新增', 'parking:add', 'BUTTON', 19, 2),
(44, '停车场编辑', 'parking:edit', 'BUTTON', 19, 3),
(45, '停车场删除', 'parking:delete', 'BUTTON', 19, 4),
(46, '扣留车辆', 'detain:manage', 'MODULE', 0, 11),
(47, '扣留查询', 'detain:query', 'BUTTON', 46, 1),
(48, '扣留入库', 'detain:add', 'BUTTON', 46, 2),
(49, '扣留编辑', 'detain:edit', 'BUTTON', 46, 3),
(50, '扣留出库', 'detain:out', 'BUTTON', 46, 4),
(51, '扣留清理', 'detain:clear', 'BUTTON', 46, 5),
(52, '吊牌打印', 'detain:print', 'BUTTON', 46, 6),
(80, '扣留删除', 'detain:delete', 'BUTTON', 46, 7),
(81, '入库吊牌', 'hangtag:manage', 'MODULE', 0, 17),
(53, '施救员移动端', 'mobile:rescuer', 'MODULE', 0, 12),
(54, '施救资料', 'rescuer:profile', 'BUTTON', 53, 1),
(55, '扫码绑车', 'rescuer:bind-vehicle', 'BUTTON', 53, 2),
(56, '施救任务', 'rescuer:task', 'BUTTON', 53, 3),
(57, '施救接单', 'rescuer:accept', 'BUTTON', 53, 4),
(58, '施救退单', 'rescuer:reject', 'BUTTON', 53, 5),
(59, '施救签到', 'rescuer:checkin', 'BUTTON', 53, 6),
(60, '现场采集', 'rescuer:scene', 'BUTTON', 53, 7),
(61, '入库登记', 'rescuer:park', 'BUTTON', 53, 8),
(62, '施救完成', 'rescuer:complete', 'BUTTON', 53, 9),
(63, '车型管理', 'vehicle-type:manage', 'MODULE', 0, 13),
(64, '车型查询', 'vehicle-type:query', 'BUTTON', 63, 1),
(65, '车型新增', 'vehicle-type:add', 'BUTTON', 63, 2),
(66, '车型编辑', 'vehicle-type:edit', 'BUTTON', 63, 3),
(67, '位置上报', 'rescuer:location', 'BUTTON', 53, 10),
(68, '事故查询', 'accident:query', 'BUTTON', 17, 1),
(69, '事故评价', 'accident:rate', 'BUTTON', 17, 2),
(70, '报表管理', 'report:manage', 'MODULE', 0, 14),
(71, '报表查询', 'report:query', 'BUTTON', 70, 1),
(72, '字典管理', 'dict:manage', 'MODULE', 0, 15),
(73, '字典查询', 'dict:query', 'BUTTON', 72, 1),
(74, '字典新增', 'dict:add', 'BUTTON', 72, 2),
(75, '字典编辑', 'dict:edit', 'BUTTON', 72, 3),
(76, '字典删除', 'dict:delete', 'BUTTON', 72, 4),
(77, '事故车认领', 'rescuer:claim', 'BUTTON', 53, 10),
(78, '操作日志', 'log:manage', 'MODULE', 0, 16),
(79, '日志查询', 'log:query', 'BUTTON', 78, 1);

-- ADMIN: 1-15 + 派单 16,19,20-66
INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT 5, id FROM `permission` WHERE id BETWEEN 1 AND 15
   OR id IN (16, 17, 19)
   OR id BETWEEN 20 AND 66
   OR id IN (68, 69, 70, 71)
   OR id BETWEEN 72 AND 81;

-- DISPATCHER: user:query（排班选人）+ 派单 + 车辆 + 片区 + 排班（无 user:manage 菜单）
INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT 2, id FROM `permission` WHERE id = 2 OR id = 16 OR id BETWEEN 20 AND 41
   OR id IN (70, 71);

-- TRAFFIC_POLICE 拥有事故处理
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (1, 17), (1, 68), (1, 69);

-- TOW_DRIVER 拥有救援执行 + 施救员移动端 53-62 + 位置上报 67 (rescuer:location) + 事故车认领 77 (rescuer:claim)
INSERT INTO `role_permission` (`role_id`, `permission_id`) VALUES (3, 18);
INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT 3, id FROM `permission` WHERE id BETWEEN 53 AND 62 OR id = 67 OR id = 77;

-- PARKING_ADMIN 拥有停车场与扣留车辆管理，含不关联工单的入库
INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT 4, id FROM `permission` WHERE id = 19 OR id BETWEEN 42 AND 52 OR id IN (80, 81);

-- Legacy accounts. Same as migrate_2026-12-17_legacy_accounts.sql
INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '金龙管理员', 'YARD_ADMIN', '旧后台管理员：车辆维护、会员、品牌与车型查看' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'YARD_ADMIN');
INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '吊牌打印岗', 'HANGTAG_PRINT', '专用打印电脑：仅入库吊牌模块' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'HANGTAG_PRINT');
INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '车辆录入', 'MINI_ENTRY', '小程序录入：查询、入库、上传' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'MINI_ENTRY');
INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '车辆出场', 'MINI_EXIT', '小程序出场：查询、出库、出场照片' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'MINI_EXIT');
INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '默认组', 'MINI_DEFAULT', '小程序默认组：录入和出场' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'MINI_DEFAULT');
INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '一大队', 'BRIGADE_1', '后台只查看一大队车辆' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'BRIGADE_1');
INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '二大队', 'BRIGADE_2', '后台只查看二大队车辆' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'BRIGADE_2');
INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '三大队', 'BRIGADE_3', '后台账号三大队，查看的是八大队车辆' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'BRIGADE_3');
INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '交警支队', 'BRIGADE_ZHI', '后台查看一大队、二大队、八大队车辆' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'BRIGADE_ZHI');

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `role` r
JOIN `permission` p ON p.permission_code IN (
    'detain:manage', 'detain:query', 'detain:add', 'detain:edit', 'detain:out',
    'detain:clear', 'detain:delete', 'detain:print', 'hangtag:manage', 'parking:query',
    'user:manage', 'user:query', 'user:add', 'user:edit', 'user:delete',
    'dict:manage', 'dict:query', 'dict:add', 'dict:edit', 'dict:delete',
    'vehicle-type:manage', 'vehicle-type:query'
)
WHERE r.role_code = 'YARD_ADMIN'
  AND NOT EXISTS (
      SELECT 1 FROM `role_permission` rp WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `role` r
JOIN `permission` p ON p.permission_code IN ('detain:query', 'detain:add', 'parking:query')
WHERE r.role_code = 'MINI_ENTRY'
  AND NOT EXISTS (
      SELECT 1 FROM `role_permission` rp WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `role` r
JOIN `permission` p ON p.permission_code IN ('detain:query', 'detain:out', 'parking:query')
WHERE r.role_code = 'MINI_EXIT'
  AND NOT EXISTS (
      SELECT 1 FROM `role_permission` rp WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `role` r
JOIN `permission` p ON p.permission_code IN ('detain:query', 'detain:add', 'detain:out', 'parking:query')
WHERE r.role_code = 'MINI_DEFAULT'
  AND NOT EXISTS (
      SELECT 1 FROM `role_permission` rp WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `role` r
JOIN `permission` p ON p.permission_code IN ('detain:manage', 'detain:query', 'parking:query')
WHERE r.role_code IN ('BRIGADE_1', 'BRIGADE_2', 'BRIGADE_3', 'BRIGADE_ZHI')
  AND NOT EXISTS (
      SELECT 1 FROM `role_permission` rp WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `role` r
JOIN `permission` p ON p.permission_code = 'hangtag:manage'
WHERE r.role_code = 'HANGTAG_PRINT'
  AND NOT EXISTS (
      SELECT 1 FROM `role_permission` rp WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO `role_detain_dept` (`role_id`, `dept_name`)
SELECT r.id, d.dept_name
FROM `role` r
JOIN (
    SELECT 'BRIGADE_1' AS role_code, '一大队' AS dept_name
    UNION ALL SELECT 'BRIGADE_2', '二大队'
    UNION ALL SELECT 'BRIGADE_3', '八大队'
    UNION ALL SELECT 'BRIGADE_ZHI', '一大队'
    UNION ALL SELECT 'BRIGADE_ZHI', '二大队'
    UNION ALL SELECT 'BRIGADE_ZHI', '八大队'
) d ON d.role_code = r.role_code
WHERE NOT EXISTS (
    SELECT 1 FROM `role_detain_dept` x WHERE x.role_id = r.id AND x.dept_name = d.dept_name
);
