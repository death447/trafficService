-- 报表权限名称曾以错误编码写入，页面显示成乱码。改回正确中文。
UPDATE `permission` SET `permission_name` = '报表管理' WHERE `id` = 70 AND `permission_code` = 'report:manage';
UPDATE `permission` SET `permission_name` = '报表查询' WHERE `id` = 71 AND `permission_code` = 'report:query';

-- 接单时间写在派车记录上，工单列是空的。补上最早一次接单时间。
UPDATE `dispatch_order` o
SET o.`accepted_at` = (
    SELECT MIN(a.`accepted_at`)
    FROM `dispatch_vehicle_assignment` a
    WHERE a.`dispatch_order_id` = o.`id` AND a.`accepted_at` IS NOT NULL
)
WHERE o.`accepted_at` IS NULL
  AND EXISTS (
    SELECT 1 FROM `dispatch_vehicle_assignment` a
    WHERE a.`dispatch_order_id` = o.`id` AND a.`accepted_at` IS NOT NULL
  );
