-- 删除本机 vue_springboot_system 里的全部表，包括 jl_* 旧表。
-- 执行后再运行 init.sql，系统从空库重新开始。
-- 不处理 jljy 库。

USE `vue_springboot_system`;

SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS `detain_media`;
DROP TABLE IF EXISTS `detained_vehicle`;
DROP TABLE IF EXISTS `parking_area`;
DROP TABLE IF EXISTS `parking_lot`;
DROP TABLE IF EXISTS `duty_schedule`;
DROP TABLE IF EXISTS `district`;
DROP TABLE IF EXISTS `dispatch_media`;
DROP TABLE IF EXISTS `dispatch_scene_vehicle`;
DROP TABLE IF EXISTS `dispatch_field_record`;
DROP TABLE IF EXISTS `dispatch_accident_vehicle`;
DROP TABLE IF EXISTS `dispatch_vehicle_assignment`;
DROP TABLE IF EXISTS `dispatch_order_evaluation`;
DROP TABLE IF EXISTS `dispatch_order`;
DROP TABLE IF EXISTS `accident_vehicle_type`;
DROP TABLE IF EXISTS `sys_dict_item`;
DROP TABLE IF EXISTS `sys_oper_log`;
DROP TABLE IF EXISTS `rescue_vehicle`;
DROP TABLE IF EXISTS `role_detain_dept`;
DROP TABLE IF EXISTS `role_permission`;
DROP TABLE IF EXISTS `user_role`;
DROP TABLE IF EXISTS `permission`;
DROP TABLE IF EXISTS `role`;
DROP TABLE IF EXISTS `user`;

DROP TABLE IF EXISTS `jl_admin`;
DROP TABLE IF EXISTS `jl_admin_log`;
DROP TABLE IF EXISTS `jl_area`;
DROP TABLE IF EXISTS `jl_attachment`;
DROP TABLE IF EXISTS `jl_auth_group`;
DROP TABLE IF EXISTS `jl_auth_group_access`;
DROP TABLE IF EXISTS `jl_auth_rule`;
DROP TABLE IF EXISTS `jl_car`;
DROP TABLE IF EXISTS `jl_category`;
DROP TABLE IF EXISTS `jl_command`;
DROP TABLE IF EXISTS `jl_config`;
DROP TABLE IF EXISTS `jl_ems`;
DROP TABLE IF EXISTS `jl_pinpai`;
DROP TABLE IF EXISTS `jl_sms`;
DROP TABLE IF EXISTS `jl_test`;
DROP TABLE IF EXISTS `jl_third`;
DROP TABLE IF EXISTS `jl_user`;
DROP TABLE IF EXISTS `jl_user_group`;
DROP TABLE IF EXISTS `jl_user_money_log`;
DROP TABLE IF EXISTS `jl_user_rule`;
DROP TABLE IF EXISTS `jl_user_score_log`;
DROP TABLE IF EXISTS `jl_user_token`;
DROP TABLE IF EXISTS `jl_version`;

SET FOREIGN_KEY_CHECKS = 1;
