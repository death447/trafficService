-- 入库吊牌独立模块：与扣留车辆里的吊牌打印权限分开。
-- 可重复执行。已有吊牌打印权限的角色会同时获得入库吊牌模块，避免原账号进不了看板。

SET NAMES utf8mb4;
USE vue_springboot_system;

INSERT INTO `permission` (`id`, `permission_name`, `permission_code`, `permission_type`, `parent_id`, `sort_order`)
SELECT 81, '入库吊牌', 'hangtag:manage', 'MODULE', 0, 17
FROM DUAL
WHERE NOT EXISTS (
    SELECT 1 FROM `permission` WHERE `permission_code` = 'hangtag:manage' OR `id` = 81
);

INSERT INTO `role` (`role_name`, `role_code`, `description`)
SELECT '吊牌打印岗', 'HANGTAG_PRINT', '专用打印电脑：仅入库吊牌模块'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `role` WHERE `role_code` = 'HANGTAG_PRINT');

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `role` r
JOIN `permission` p ON p.permission_code = 'hangtag:manage'
WHERE r.role_code IN ('ADMIN', 'PARKING_ADMIN', 'YARD_ADMIN', 'HANGTAG_PRINT')
  AND NOT EXISTS (
      SELECT 1 FROM `role_permission` rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `role` r
JOIN `role_permission` rp_print ON rp_print.role_id = r.id
JOIN `permission` print_perm ON print_perm.id = rp_print.permission_id AND print_perm.permission_code = 'detain:print'
JOIN `permission` p ON p.permission_code = 'hangtag:manage'
WHERE NOT EXISTS (
    SELECT 1 FROM `role_permission` rp
    WHERE rp.role_id = r.id AND rp.permission_id = p.id
);
