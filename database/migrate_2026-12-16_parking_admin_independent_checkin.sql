-- 停车场管理员可以不关联事故工单办理入库。已有库补这一条权限。
INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT 4, 48 FROM DUAL
WHERE NOT EXISTS (
  SELECT 1 FROM `role_permission` WHERE `role_id` = 4 AND `permission_id` = 48
);
