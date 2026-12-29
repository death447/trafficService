-- 金龙管理员可维护字典：新增、编辑、删除。
-- 可重复执行。执行后已登录账号刷新页面即可拿到新权限。

SET NAMES utf8mb4;
USE vue_springboot_system;

INSERT INTO `role_permission` (`role_id`, `permission_id`)
SELECT r.id, p.id
FROM `role` r
JOIN `permission` p ON p.permission_code IN ('dict:add', 'dict:edit', 'dict:delete')
WHERE r.role_code = 'YARD_ADMIN'
  AND NOT EXISTS (
      SELECT 1 FROM `role_permission` rp
      WHERE rp.role_id = r.id AND rp.permission_id = p.id
  );
