-- 创建管理员账号 admin，并挂上系统管理员角色。
-- 登录密码：admin1234567

USE vue_springboot_system;

INSERT INTO `user` (`username`, `email`, `password`, `phone`, `real_name`, `status`)
SELECT 'admin', 'admin@example.com',
       '$2a$10$xOiq0HbnZgP/0vO3XMUqzujFkA6Rx1bmsbtcHMI.WmiqAU8LibVGy',
       '13800000000', '系统管理员', 1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM `user` WHERE `username` = 'admin');

INSERT INTO `user_role` (`user_id`, `role_id`)
SELECT u.id, r.id
FROM `user` u
JOIN `role` r ON r.role_code = 'ADMIN'
WHERE u.username = 'admin'
  AND NOT EXISTS (
      SELECT 1 FROM `user_role` ur WHERE ur.user_id = u.id AND ur.role_id = r.id
  );
