-- Migrate jl_admin / jl_user accounts. Usernames stay the same.
-- Initial password for every migrated account: admin1234567
-- Does not modify jl_* tables.

SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS `role_detain_dept` (
  `role_id` BIGINT NOT NULL,
  `dept_name` VARCHAR(50) NOT NULL,
  PRIMARY KEY (`role_id`, `dept_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色可查看的扣押部门，空表示不限';

INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '金龙管理员', 'YARD_ADMIN', '旧后台管理员：车辆维护、会员、品牌与车型查看' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'YARD_ADMIN');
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
    'detain:clear', 'detain:delete', 'detain:print', 'parking:query',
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

-- admin 同时是旧后台超级账号，只改密码，保留系统管理员角色。
UPDATE `user`
SET `password` = '$2a$10$xOiq0HbnZgP/0vO3XMUqzujFkA6Rx1bmsbtcHMI.WmiqAU8LibVGy'
WHERE `username` = 'admin';

-- username, email, phone, real_name, role_code
-- phone 空串写成 NULL。同一账号可插多行以挂多个角色。
INSERT INTO `user` (`username`, `email`, `password`, `phone`, `real_name`, `status`)
SELECT v.username, CONCAT(v.username, '@legacy.local'),
       '$2a$10$xOiq0HbnZgP/0vO3XMUqzujFkA6Rx1bmsbtcHMI.WmiqAU8LibVGy',
       NULLIF(v.phone, ''), v.real_name, 1
FROM (
    SELECT 'jinlong' AS username, '' AS phone, '金龙管理员' AS real_name
    UNION ALL SELECT 'chenym', '', '陈奕铭'
    UNION ALL SELECT 'luyongq', '', '陆永清'
    UNION ALL SELECT 'shenhongp', '15268328085', '沈洪萍'
    UNION ALL SELECT 'zhangjw', '18057308787', '张竞炜'
    UNION ALL SELECT 'lihaim', '', '李海民'
    UNION ALL SELECT 'caohm', '', '曹海良'
    UNION ALL SELECT 'tanzh', '', '谈振华'
    UNION ALL SELECT 'zhurh', '', '朱荣华'
    UNION ALL SELECT 'daijj', '', '戴建军'
    UNION ALL SELECT 'zhouwz', '', '周伟忠'
    UNION ALL SELECT 'wuguom', '', '吴国明'
    UNION ALL SELECT 'gaoxf', '', '高学峰'
    UNION ALL SELECT 'taozx', '', '陶志先'
    UNION ALL SELECT 'zhangxj', '', '张晓军'
    UNION ALL SELECT 'yanggq', '', '杨根泉'
    UNION ALL SELECT 'chengjl', '', '程晋龙'
    UNION ALL SELECT 'wangyx', '', '王叶祥'
    UNION ALL SELECT 'zhangqf', '', '张其峰'
    UNION ALL SELECT 'feihw', '', '费宏伟'
    UNION ALL SELECT 'feizr', '13967353338', '费峥嵘'
    UNION ALL SELECT 'gaomq', '15557364675', '高铭泉'
    UNION ALL SELECT 'zhouhh', '13706733110', '周海华'
    UNION ALL SELECT 'fangmd', '18358344578', '方明东'
    UNION ALL SELECT 'daiwenjie', '18258314906', '代文杰'
    UNION ALL SELECT 'tangyit', '13758076079', '唐怡涛'
    UNION ALL SELECT 'guanrx', '18157343000', '管荣翔'
    UNION ALL SELECT 'chuchangyuan', '17757363816', '出场员'
    UNION ALL SELECT 'fangrh', '', '方荣华'
    UNION ALL SELECT 'taojz', '', '陶加忠'
    UNION ALL SELECT 'tcc123', '17757387190', '出场员2'
    UNION ALL SELECT 'zhangyx', '13706581719', '张宇翔'
    UNION ALL SELECT 'dongsd', '13575349526', '董顺党'
    UNION ALL SELECT 'yidadui', '', '一大队'
    UNION ALL SELECT 'erdadui', '', '二大队'
    UNION ALL SELECT 'sandadui', '', '三大队'
    UNION ALL SELECT 'zhidui', '', '交警支队'
) v
WHERE NOT EXISTS (SELECT 1 FROM `user` u WHERE u.username = v.username);

INSERT INTO `user_role` (`user_id`, `role_id`)
SELECT u.id, r.id
FROM (
    SELECT 'jinlong' AS username, 'YARD_ADMIN' AS role_code
    UNION ALL SELECT 'jinlong', 'MINI_DEFAULT'
    UNION ALL SELECT 'chenym', 'MINI_DEFAULT'
    UNION ALL SELECT 'luyongq', 'MINI_DEFAULT'
    UNION ALL SELECT 'shenhongp', 'MINI_DEFAULT'
    UNION ALL SELECT 'zhangjw', 'MINI_DEFAULT'
    UNION ALL SELECT 'lihaim', 'MINI_ENTRY'
    UNION ALL SELECT 'caohm', 'MINI_ENTRY'
    UNION ALL SELECT 'tanzh', 'MINI_ENTRY'
    UNION ALL SELECT 'zhurh', 'MINI_ENTRY'
    UNION ALL SELECT 'daijj', 'MINI_ENTRY'
    UNION ALL SELECT 'zhouwz', 'MINI_ENTRY'
    UNION ALL SELECT 'wuguom', 'MINI_ENTRY'
    UNION ALL SELECT 'gaoxf', 'MINI_ENTRY'
    UNION ALL SELECT 'taozx', 'MINI_ENTRY'
    UNION ALL SELECT 'zhangxj', 'MINI_ENTRY'
    UNION ALL SELECT 'yanggq', 'MINI_ENTRY'
    UNION ALL SELECT 'chengjl', 'MINI_ENTRY'
    UNION ALL SELECT 'wangyx', 'MINI_ENTRY'
    UNION ALL SELECT 'zhangqf', 'MINI_ENTRY'
    UNION ALL SELECT 'feihw', 'MINI_ENTRY'
    UNION ALL SELECT 'feizr', 'MINI_ENTRY'
    UNION ALL SELECT 'gaomq', 'MINI_ENTRY'
    UNION ALL SELECT 'zhouhh', 'MINI_ENTRY'
    UNION ALL SELECT 'fangmd', 'MINI_ENTRY'
    UNION ALL SELECT 'daiwenjie', 'MINI_ENTRY'
    UNION ALL SELECT 'tangyit', 'MINI_ENTRY'
    UNION ALL SELECT 'guanrx', 'MINI_ENTRY'
    UNION ALL SELECT 'chuchangyuan', 'MINI_EXIT'
    UNION ALL SELECT 'fangrh', 'MINI_EXIT'
    UNION ALL SELECT 'taojz', 'MINI_EXIT'
    UNION ALL SELECT 'tcc123', 'MINI_EXIT'
    UNION ALL SELECT 'zhangyx', 'MINI_EXIT'
    UNION ALL SELECT 'dongsd', 'MINI_EXIT'
    UNION ALL SELECT 'yidadui', 'BRIGADE_1'
    UNION ALL SELECT 'erdadui', 'BRIGADE_2'
    UNION ALL SELECT 'sandadui', 'BRIGADE_3'
    UNION ALL SELECT 'zhidui', 'BRIGADE_ZHI'
) v
JOIN `user` u ON u.username = v.username
JOIN `role` r ON r.role_code = v.role_code
WHERE NOT EXISTS (
    SELECT 1 FROM `user_role` ur WHERE ur.user_id = u.id AND ur.role_id = r.id
);
