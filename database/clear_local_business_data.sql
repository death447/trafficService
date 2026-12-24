-- 清空本地非权限数据。只用于本机 vue_springboot_system。
-- 只保留账号、角色、权限及其关联，以及片区：user、role、permission、user_role、role_permission、role_detain_dept、district。
-- 停车场、区域、字典、车型、排班、施救车辆、业务单据、操作日志都会删除。
-- 不执行 init.sql。jl_* 旧表保留，供后续导入，运行时系统不再读取这些表。

USE `vue_springboot_system`;

SET FOREIGN_KEY_CHECKS = 0;

DELETE FROM `detain_media`;
DELETE FROM `detained_vehicle`;
DELETE FROM `dispatch_order_evaluation`;
DELETE FROM `dispatch_media`;
DELETE FROM `dispatch_scene_vehicle`;
DELETE FROM `dispatch_field_record`;
DELETE FROM `dispatch_accident_vehicle`;
DELETE FROM `dispatch_vehicle_assignment`;
DELETE FROM `dispatch_order`;
DELETE FROM `sys_oper_log`;
DELETE FROM `duty_schedule`;
DELETE FROM `parking_area`;
DELETE FROM `parking_lot`;
DELETE FROM `rescue_vehicle`;
DELETE FROM `accident_vehicle_type`;
DELETE FROM `sys_dict_item`;

SET FOREIGN_KEY_CHECKS = 1;

ALTER TABLE `detain_media` AUTO_INCREMENT = 1;
ALTER TABLE `detained_vehicle` AUTO_INCREMENT = 1;
ALTER TABLE `dispatch_order_evaluation` AUTO_INCREMENT = 1;
ALTER TABLE `dispatch_media` AUTO_INCREMENT = 1;
ALTER TABLE `dispatch_scene_vehicle` AUTO_INCREMENT = 1;
ALTER TABLE `dispatch_field_record` AUTO_INCREMENT = 1;
ALTER TABLE `dispatch_accident_vehicle` AUTO_INCREMENT = 1;
ALTER TABLE `dispatch_vehicle_assignment` AUTO_INCREMENT = 1;
ALTER TABLE `dispatch_order` AUTO_INCREMENT = 1;
ALTER TABLE `sys_oper_log` AUTO_INCREMENT = 1;
ALTER TABLE `duty_schedule` AUTO_INCREMENT = 1;
ALTER TABLE `parking_area` AUTO_INCREMENT = 1;
ALTER TABLE `parking_lot` AUTO_INCREMENT = 1;
ALTER TABLE `rescue_vehicle` AUTO_INCREMENT = 1;
ALTER TABLE `accident_vehicle_type` AUTO_INCREMENT = 1;
ALTER TABLE `sys_dict_item` AUTO_INCREMENT = 1;
