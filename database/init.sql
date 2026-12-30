CREATE DATABASE IF NOT EXISTS vue_springboot_system DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE vue_springboot_system;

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
SET FOREIGN_KEY_CHECKS = 1;

CREATE TABLE `user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `username` VARCHAR(50) NOT NULL COMMENT '用户名',
  `email` VARCHAR(100) NOT NULL COMMENT '邮箱',
  `password` VARCHAR(255) NOT NULL COMMENT '密码',
  `phone` VARCHAR(20) DEFAULT NULL COMMENT '手机号',
  `real_name` VARCHAR(50) DEFAULT NULL COMMENT '真实姓名',
  `status` TINYINT DEFAULT 1 COMMENT '状态：1-启用，0-停用',
  `dingtalk_userid` VARCHAR(64) DEFAULT NULL COMMENT '钉钉 userid',
  `dingtalk_bound_at` DATETIME DEFAULT NULL COMMENT '钉钉绑定时间',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`),
  UNIQUE KEY `uk_email` (`email`),
  UNIQUE KEY `uk_phone` (`phone`),
  UNIQUE KEY `uk_dingtalk_userid` (`dingtalk_userid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户表';

CREATE TABLE `role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `role_name` VARCHAR(50) NOT NULL,
  `role_code` VARCHAR(50) NOT NULL,
  `description` VARCHAR(200) DEFAULT NULL,
  `status` TINYINT DEFAULT 1,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色表';

CREATE TABLE `permission` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `permission_name` VARCHAR(100) NOT NULL,
  `permission_code` VARCHAR(100) NOT NULL,
  `permission_type` VARCHAR(20) NOT NULL COMMENT 'MODULE/BUTTON/API',
  `parent_id` BIGINT DEFAULT 0,
  `description` VARCHAR(200) DEFAULT NULL,
  `sort_order` INT DEFAULT 0,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_permission_code` (`permission_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='权限表';

CREATE TABLE `user_role` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `user_id` BIGINT NOT NULL,
  `role_id` BIGINT NOT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_role` (`user_id`, `role_id`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_role_id` (`role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户角色关联表';

CREATE TABLE `role_permission` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `role_id` BIGINT NOT NULL,
  `permission_id` BIGINT NOT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_role_permission` (`role_id`, `permission_id`),
  KEY `idx_role_id` (`role_id`),
  KEY `idx_permission_id` (`permission_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色权限关联表';

CREATE TABLE `role_detain_dept` (
  `role_id` BIGINT NOT NULL,
  `dept_name` VARCHAR(50) NOT NULL,
  PRIMARY KEY (`role_id`, `dept_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色可查看的扣押部门，空表示不限';

CREATE TABLE `rescue_vehicle` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `plate_no` VARCHAR(20) NOT NULL COMMENT '车牌',
  `vehicle_type` VARCHAR(50) NOT NULL COMMENT '车辆类型：TOW/CLEARANCE/OTHER 等',
  `color` VARCHAR(30) DEFAULT NULL,
  `equipment` VARCHAR(200) DEFAULT NULL COMMENT '配备装备',
  `longitude` DECIMAL(10,7) DEFAULT NULL,
  `latitude` DECIMAL(10,7) DEFAULT NULL,
  `location_updated_at` DATETIME DEFAULT NULL COMMENT '最近一次移动端 GPS 上报时间',
  `status` VARCHAR(20) NOT NULL DEFAULT 'IDLE' COMMENT 'IDLE/BUSY/OFFLINE',
  `district_id` BIGINT DEFAULT NULL COMMENT '预留片区',
  `driver_user_id` BIGINT DEFAULT NULL COMMENT '绑定施救员 user.id',
  `remark` VARCHAR(200) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_plate_no` (`plate_no`),
  KEY `idx_status` (`status`),
  KEY `idx_district_id` (`district_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='施救车辆';

CREATE TABLE `dispatch_order` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `order_no` VARCHAR(32) NOT NULL COMMENT '业务单号',
  `accident_address` VARCHAR(255) NOT NULL,
  `longitude` DECIMAL(10,7) DEFAULT NULL,
  `latitude` DECIMAL(10,7) DEFAULT NULL,
  `rescue_reason` VARCHAR(500) DEFAULT NULL,
  `plate_no` VARCHAR(20) DEFAULT NULL COMMENT '事故车辆车牌',
  `vehicle_type_id` BIGINT DEFAULT NULL COMMENT '事故车型字典 id',
  `vehicle_type_name` VARCHAR(50) DEFAULT NULL COMMENT '车型名称快照',
  `party_name` VARCHAR(50) DEFAULT NULL COMMENT '事故当事人',
  `party_phone` VARCHAR(20) DEFAULT NULL COMMENT '联系方式/手机号码',
  `status` VARCHAR(20) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/DISPATCHED/ACCEPTED/COMPLETED/ABORTED',
  `dispatcher_id` BIGINT NOT NULL COMMENT '创建调度员 user.id',
  `vehicle_id` BIGINT DEFAULT NULL,
  `rescuer_id` BIGINT DEFAULT NULL COMMENT '施救员 user.id',
  `abort_reason` VARCHAR(500) DEFAULT NULL,
  `dispatched_at` DATETIME DEFAULT NULL,
  `completed_at` DATETIME DEFAULT NULL,
  `accepted_at` DATETIME DEFAULT NULL COMMENT '接单时间',
  `checked_in_at` DATETIME DEFAULT NULL COMMENT '签到时间',
  `checkin_lng` DECIMAL(10,7) DEFAULT NULL,
  `checkin_lat` DECIMAL(10,7) DEFAULT NULL,
  `checkin_mode` VARCHAR(20) DEFAULT NULL COMMENT 'AUTO/MANUAL',
  `checkin_remark` VARCHAR(500) DEFAULT NULL,
  `reject_reason` VARCHAR(500) DEFAULT NULL COMMENT '最近退单原因',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_status` (`status`),
  KEY `idx_dispatcher_id` (`dispatcher_id`),
  KEY `idx_vehicle_id` (`vehicle_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='救援工单';

CREATE TABLE `dispatch_vehicle_assignment` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dispatch_order_id` BIGINT NOT NULL,
  `vehicle_id` BIGINT NOT NULL,
  `rescuer_id` BIGINT NOT NULL COMMENT '派单时车辆绑定司机',
  `status` VARCHAR(20) NOT NULL COMMENT 'DISPATCHED/ACCEPTED/COMPLETED/REJECTED/ABORTED',
  `dispatched_at` DATETIME DEFAULT NULL,
  `accepted_at` DATETIME DEFAULT NULL,
  `checked_in_at` DATETIME DEFAULT NULL,
  `checkin_lng` DECIMAL(10,7) DEFAULT NULL,
  `checkin_lat` DECIMAL(10,7) DEFAULT NULL,
  `checkin_mode` VARCHAR(20) DEFAULT NULL,
  `checkin_remark` VARCHAR(500) DEFAULT NULL,
  `reject_reason` VARCHAR(500) DEFAULT NULL,
  `completed_at` DATETIME DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  `active_vehicle_id` BIGINT GENERATED ALWAYS AS (
    CASE WHEN `status` IN ('DISPATCHED', 'ACCEPTED') THEN `vehicle_id` ELSE NULL END
  ) STORED COMMENT '进行中派车才参与唯一约束，终态记录为空',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_active_vehicle` (`dispatch_order_id`, `active_vehicle_id`),
  KEY `idx_rescuer_status` (`rescuer_id`, `status`),
  KEY `idx_vehicle_status` (`vehicle_id`, `status`),
  KEY `idx_order_id` (`dispatch_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工单-施救车赋值';

CREATE TABLE `dispatch_accident_vehicle` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dispatch_order_id` BIGINT NOT NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `handle_assignment_id` BIGINT DEFAULT NULL COMMENT '认领该车的派车记录 dispatch_vehicle_assignment.id',
  `handle_status` VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/HANDLING/DONE/SELF_LEFT',
  `claimed_at` DATETIME DEFAULT NULL COMMENT '认领时刻',
  `handle_remark` VARCHAR(200) DEFAULT NULL COMMENT '免拖原因或改派说明',
  `plate_no` VARCHAR(20) NOT NULL,
  `vehicle_type_id` BIGINT DEFAULT NULL,
  `vehicle_type_name` VARCHAR(50) DEFAULT NULL,
  `party_name` VARCHAR(50) DEFAULT NULL,
  `party_phone` VARCHAR(20) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_id` (`dispatch_order_id`),
  KEY `idx_plate_no` (`plate_no`),
  KEY `idx_order_handle` (`dispatch_order_id`, `handle_status`),
  KEY `idx_handle_assignment` (`handle_assignment_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工单事故车辆';

CREATE TABLE `accident_vehicle_type` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(50) NOT NULL COMMENT '车型名称',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序，越小越靠前',
  `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED/DISABLED',
  `remark` VARCHAR(200) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='事故车型字典';

CREATE TABLE `sys_dict_item` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dict_type` VARCHAR(32) NOT NULL COMMENT '字典类型：DETAIN_DEPT/RESCUE_METHOD/VEHICLE_TYPE/VEHICLE_COLOR/VEHICLE_BRAND',
  `name` VARCHAR(100) NOT NULL COMMENT '显示名称',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序，越小越靠前',
  `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED/DISABLED',
  `remark` VARCHAR(200) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dict_type_name` (`dict_type`, `name`),
  KEY `idx_dict_type` (`dict_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统字典项';

CREATE TABLE `dispatch_field_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dispatch_order_id` BIGINT NOT NULL,
  `assignment_id` BIGINT DEFAULT NULL COMMENT '所属赋值',
  `plate_no` VARCHAR(20) DEFAULT NULL,
  `vehicle_type` VARCHAR(50) DEFAULT NULL,
  `damage_desc` VARCHAR(1000) DEFAULT NULL,
  `scene_remark` VARCHAR(500) DEFAULT NULL,
  `park_address` VARCHAR(255) DEFAULT NULL,
  `park_remark` VARCHAR(500) DEFAULT NULL,
  `scene_submitted_at` DATETIME DEFAULT NULL,
  `park_submitted_at` DATETIME DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_assignment_id` (`assignment_id`),
  KEY `idx_dispatch_order_id` (`dispatch_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工单现场与入库登记';

CREATE TABLE `dispatch_scene_vehicle` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dispatch_order_id` BIGINT NOT NULL,
  `assignment_id` BIGINT DEFAULT NULL COMMENT '所属赋值',
  `accident_vehicle_id` BIGINT DEFAULT NULL COMMENT '对应 dispatch_accident_vehicle.id',
  `plate_no` VARCHAR(20) DEFAULT NULL,
  `vehicle_type` VARCHAR(50) DEFAULT NULL,
  `damage_desc` VARCHAR(1000) DEFAULT NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_accident_vehicle` (`dispatch_order_id`, `accident_vehicle_id`),
  KEY `idx_order_id` (`dispatch_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工单现场采集-逐车';

CREATE TABLE `dispatch_media` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dispatch_order_id` BIGINT NOT NULL,
  `assignment_id` BIGINT DEFAULT NULL COMMENT '所属赋值',
  `accident_vehicle_id` BIGINT DEFAULT NULL COMMENT '所属事故车',
  `biz_type` VARCHAR(20) NOT NULL COMMENT 'DAMAGE/PARK',
  `file_path` VARCHAR(500) NOT NULL,
  `sort_order` INT DEFAULT 0,
  `uploaded_by` BIGINT NOT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_order_biz` (`dispatch_order_id`, `biz_type`),
  KEY `idx_assignment_id` (`assignment_id`),
  KEY `idx_accident_vehicle_id` (`accident_vehicle_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工单现场媒体';

CREATE TABLE `district` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL COMMENT '片区名称',
  `code` VARCHAR(50) NOT NULL COMMENT '片区编码',
  `fence_json` TEXT NOT NULL COMMENT '多边形顶点 JSON：[{lng,lat},...]',
  `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED/DISABLED',
  `remark` VARCHAR(200) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='片区电子围栏';

CREATE TABLE `duty_schedule` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `duty_date` DATE NOT NULL COMMENT '值班归属日（用于列表筛选）',
  `start_time` DATETIME NOT NULL COMMENT '班次开始',
  `end_time` DATETIME NOT NULL COMMENT '班次结束（可跨日）',
  `user_id` BIGINT NOT NULL COMMENT '值班人 user.id',
  `role_type` VARCHAR(30) NOT NULL COMMENT 'DISPATCHER/TOW_DRIVER',
  `district_id` BIGINT DEFAULT NULL COMMENT '可选片区',
  `vehicle_id` BIGINT DEFAULT NULL COMMENT '施救班次必填；调度班次必须为空',
  `remark` VARCHAR(200) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_duty_date` (`duty_date`),
  KEY `idx_user_id` (`user_id`),
  KEY `idx_vehicle_id` (`vehicle_id`),
  KEY `idx_district_id` (`district_id`),
  KEY `idx_start_end` (`start_time`, `end_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='值班排班';

CREATE TABLE `parking_lot` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `name` VARCHAR(100) NOT NULL COMMENT '停车场名称',
  `code` VARCHAR(50) NOT NULL COMMENT '编码，唯一',
  `address` VARCHAR(255) DEFAULT NULL,
  `contact_name` VARCHAR(50) DEFAULT NULL,
  `contact_phone` VARCHAR(20) DEFAULT NULL,
  `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED/DISABLED',
  `remark` VARCHAR(200) DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`),
  KEY `idx_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='停车场';

CREATE TABLE `parking_area` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `parking_lot_id` BIGINT NOT NULL COMMENT '所属停车场',
  `name` VARCHAR(100) NOT NULL COMMENT '区域名称',
  `status` VARCHAR(20) NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED/DISABLED',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_lot_name` (`parking_lot_id`, `name`),
  KEY `idx_parking_lot_id` (`parking_lot_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='停车场停放区域';

CREATE TABLE `detained_vehicle` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `detain_no` VARCHAR(64) NOT NULL COMMENT '扣押编号（手填凭证编码），唯一',
  `entry_no` VARCHAR(32) DEFAULT NULL COMMENT '入场编号，系统生成',
  `plate_no` VARCHAR(20) NOT NULL COMMENT '车牌',
  `vehicle_type` VARCHAR(50) DEFAULT NULL COMMENT '车辆类型文本',
  `brand_model` VARCHAR(100) DEFAULT NULL COMMENT '厂牌型号',
  `vehicle_color` VARCHAR(30) DEFAULT NULL COMMENT '车辆颜色',
  `mileage` VARCHAR(50) DEFAULT NULL COMMENT '行驶里程',
  `important_equipment` VARCHAR(200) DEFAULT NULL COMMENT '重要装备',
  `has_key` VARCHAR(8) DEFAULT NULL COMMENT 'YES/NO',
  `key_no` VARCHAR(32) DEFAULT NULL COMMENT '钥匙编号',
  `parking_lot_id` BIGINT NOT NULL COMMENT '所属停车场',
  `parking_area_id` BIGINT DEFAULT NULL COMMENT '停放区域',
  `stall_no` VARCHAR(50) DEFAULT NULL COMMENT '车位编号',
  `source_area` VARCHAR(100) DEFAULT NULL COMMENT '原区域，旧系统区域原文',
  `dispatch_order_id` BIGINT DEFAULT NULL COMMENT '可选关联救援工单',
  `detain_dept` VARCHAR(100) DEFAULT NULL COMMENT '扣留部门',
  `rescuer_name` VARCHAR(50) DEFAULT NULL COMMENT '施救人员',
  `rescue_reason` VARCHAR(20) DEFAULT NULL COMMENT 'ACCIDENT/ILLEGAL/RESCUE',
  `rescue_method` VARCHAR(100) DEFAULT NULL COMMENT '施救方式',
  `rescue_time` DATETIME DEFAULT NULL COMMENT '施救时间',
  `rescue_address` VARCHAR(255) DEFAULT NULL COMMENT '施救地点',
  `status` VARCHAR(20) NOT NULL DEFAULT 'IN_YARD' COMMENT 'IN_YARD/OUT/CLEARED',
  `in_time` DATETIME NOT NULL COMMENT '入库时间',
  `out_time` DATETIME DEFAULT NULL,
  `cleared_at` DATETIME DEFAULT NULL,
  `operator_in_id` BIGINT DEFAULT NULL COMMENT '入库操作人 user.id',
  `operator_in_name` VARCHAR(50) DEFAULT NULL COMMENT '入库经办人姓名',
  `operator_out_id` BIGINT DEFAULT NULL COMMENT '出库操作人 user.id',
  `operator_out_name` VARCHAR(50) DEFAULT NULL COMMENT '出库经办人姓名',
  `remark` VARCHAR(200) DEFAULT NULL,
  `hangtag_printed` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '吊牌是否已打印 0未打印 1已打印',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  `update_time` DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_detain_no` (`detain_no`),
  UNIQUE KEY `uk_entry_no` (`entry_no`),
  KEY `idx_plate_no` (`plate_no`),
  KEY `idx_status` (`status`),
  KEY `idx_parking_lot_id` (`parking_lot_id`),
  KEY `idx_parking_area_id` (`parking_area_id`),
  KEY `idx_dispatch_order_id` (`dispatch_order_id`),
  KEY `idx_hangtag_printed` (`hangtag_printed`, `status`, `id`)
) ENGINE=InnoDB AUTO_INCREMENT=100000 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='扣留车辆';

CREATE TABLE `detain_media` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `detain_id` BIGINT NOT NULL,
  `biz_type` VARCHAR(20) NOT NULL COMMENT 'SCENE/PARK/OUT/CLEAR',
  `file_path` VARCHAR(255) NOT NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `uploaded_by` BIGINT DEFAULT NULL,
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_detain_id` (`detain_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='扣车现场/停放照片';

CREATE TABLE `dispatch_order_evaluation` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `dispatch_order_id` BIGINT NOT NULL COMMENT '工单 id',
  `rater_user_id` BIGINT NOT NULL COMMENT '评价人',
  `score_punctual` TINYINT NOT NULL COMMENT '到达及时 1-5',
  `score_standard` TINYINT NOT NULL COMMENT '处置规范 1-5',
  `score_safety` TINYINT NOT NULL COMMENT '操作安全 1-5',
  `score_attitude` TINYINT NOT NULL COMMENT '服务态度 1-5',
  `comment` VARCHAR(500) DEFAULT NULL COMMENT '反馈意见',
  `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_dispatch_order_id` (`dispatch_order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='交警工单评价';

CREATE TABLE `sys_oper_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `module` VARCHAR(50) NOT NULL COMMENT '模块名',
  `action` VARCHAR(50) NOT NULL COMMENT '操作名',
  `biz_type` VARCHAR(50) DEFAULT NULL COMMENT '业务类型',
  `biz_id` BIGINT DEFAULT NULL COMMENT '业务主键',
  `biz_no` VARCHAR(64) DEFAULT NULL COMMENT '业务单号',
  `operator_id` BIGINT DEFAULT NULL COMMENT '操作人 id',
  `operator_name` VARCHAR(50) DEFAULT NULL COMMENT '操作人账号快照',
  `operator_real_name` VARCHAR(50) DEFAULT NULL COMMENT '操作人姓名快照',
  `operator_type` VARCHAR(20) DEFAULT NULL COMMENT 'PC/MOBILE',
  `request_method` VARCHAR(10) DEFAULT NULL,
  `request_url` VARCHAR(300) DEFAULT NULL,
  `class_method` VARCHAR(200) DEFAULT NULL,
  `request_params` TEXT COMMENT '入参 JSON（脱敏、截断）',
  `response_body` MEDIUMTEXT COMMENT '响应 JSON（脱敏、截断）',
  `status` TINYINT NOT NULL DEFAULT 1 COMMENT '1成功 0失败',
  `error_msg` VARCHAR(1000) DEFAULT NULL,
  `cost_ms` INT DEFAULT NULL,
  `client_ip` VARCHAR(64) DEFAULT NULL,
  `user_agent` VARCHAR(500) DEFAULT NULL,
  `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_log_create_time` (`create_time`),
  KEY `idx_log_operator` (`operator_id`),
  KEY `idx_log_biz_no` (`biz_no`),
  KEY `idx_log_module` (`module`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='操作日志';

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

INSERT INTO `accident_vehicle_type` (`name`, `sort_order`, `status`) VALUES
('轿车', 1, 'ENABLED'),
('大客车', 2, 'ENABLED'),
('半挂货车', 3, 'ENABLED'),
('黄牌大货车', 4, 'ENABLED'),
('蓝牌大货车', 5, 'ENABLED'),
('厢式货车', 6, 'ENABLED'),
('面包车', 7, 'ENABLED'),
('房车', 8, 'ENABLED'),
('越野车', 9, 'ENABLED'),
('三轮机动车', 10, 'ENABLED'),
('三轮电动车', 11, 'ENABLED'),
('人力三轮车', 12, 'ENABLED'),
('二轮摩托', 13, 'ENABLED'),
('二轮电动车', 14, 'ENABLED'),
('自行车', 15, 'ENABLED'),
('残疾车', 16, 'ENABLED'),
('其他', 17, 'ENABLED');

INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`) VALUES
('DETAIN_DEPT', '一大队', 1, 'ENABLED'),
('DETAIN_DEPT', '二大队', 2, 'ENABLED'),
('DETAIN_DEPT', '八大队', 3, 'ENABLED'),
('DETAIN_DEPT', '四大队', 4, 'ENABLED'),
('DETAIN_DEPT', '七大队', 5, 'ENABLED'),
('RESCUE_METHOD', '清障', 1, 'ENABLED'),
('RESCUE_METHOD', '装到场', 2, 'ENABLED'),
('RESCUE_METHOD', '自开', 3, 'ENABLED'),
('RESCUE_METHOD', '其他', 4, 'ENABLED'),
('RESCUE_METHOD', '金通吊拖', 5, 'ENABLED'),
('RESCUE_METHOD', '金通大拖', 6, 'ENABLED'),
('VEHICLE_TYPE', '轿车', 1, 'ENABLED'),
('VEHICLE_TYPE', '大客车', 2, 'ENABLED'),
('VEHICLE_TYPE', '半挂货车', 3, 'ENABLED'),
('VEHICLE_TYPE', '黄牌大货车', 4, 'ENABLED'),
('VEHICLE_TYPE', '蓝牌大货车', 5, 'ENABLED'),
('VEHICLE_TYPE', '厢式货车', 6, 'ENABLED'),
('VEHICLE_TYPE', '面包车', 7, 'ENABLED'),
('VEHICLE_TYPE', '房车', 8, 'ENABLED'),
('VEHICLE_TYPE', '越野车', 9, 'ENABLED'),
('VEHICLE_TYPE', '三轮机动车', 10, 'ENABLED'),
('VEHICLE_TYPE', '三轮电动车', 11, 'ENABLED'),
('VEHICLE_TYPE', '人力三轮车', 12, 'ENABLED'),
('VEHICLE_TYPE', '二轮摩托', 13, 'ENABLED'),
('VEHICLE_TYPE', '二轮电动车', 14, 'ENABLED'),
('VEHICLE_TYPE', '自行车', 15, 'ENABLED'),
('VEHICLE_TYPE', '残疾车', 16, 'ENABLED'),
('VEHICLE_TYPE', '其他', 17, 'ENABLED'),
('VEHICLE_COLOR', '红色', 1, 'ENABLED'),
('VEHICLE_COLOR', '橙色', 2, 'ENABLED'),
('VEHICLE_COLOR', '黄色', 3, 'ENABLED'),
('VEHICLE_COLOR', '绿色', 4, 'ENABLED'),
('VEHICLE_COLOR', '蓝色', 5, 'ENABLED'),
('VEHICLE_COLOR', '黑色', 6, 'ENABLED'),
('VEHICLE_COLOR', '白色', 7, 'ENABLED'),
('VEHICLE_COLOR', '灰色', 8, 'ENABLED'),
('VEHICLE_COLOR', '棕色', 9, 'ENABLED'),
('VEHICLE_COLOR', '其他', 10, 'ENABLED');

INSERT INTO `sys_dict_item` (`dict_type`, `name`, `sort_order`, `status`, `remark`) VALUES
('VEHICLE_BRAND', '奥迪', 1, 'ENABLED', 'A'),
('VEHICLE_BRAND', '阿尔法·罗密欧', 2, 'ENABLED', 'A'),
('VEHICLE_BRAND', '阿斯顿·马丁', 3, 'ENABLED', 'A'),
('VEHICLE_BRAND', '爱驰', 4, 'ENABLED', 'A'),
('VEHICLE_BRAND', 'ARCFOX极狐', 5, 'ENABLED', 'A'),
('VEHICLE_BRAND', 'AITO', 6, 'ENABLED', 'A'),
('VEHICLE_BRAND', '阿维塔', 7, 'ENABLED', 'A'),
('VEHICLE_BRAND', '宝骏', 8, 'ENABLED', 'B'),
('VEHICLE_BRAND', '宝马', 9, 'ENABLED', 'B'),
('VEHICLE_BRAND', '保时捷', 10, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北汽制造', 11, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北汽幻速', 12, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北京汽车（绅宝）', 13, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北汽威旺', 14, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北汽新能源', 15, 'ENABLED', 'B'),
('VEHICLE_BRAND', '奔驰', 16, 'ENABLED', 'B'),
('VEHICLE_BRAND', '奔腾', 17, 'ENABLED', 'B'),
('VEHICLE_BRAND', '本田', 18, 'ENABLED', 'B'),
('VEHICLE_BRAND', '比亚迪', 19, 'ENABLED', 'B'),
('VEHICLE_BRAND', '标致', 20, 'ENABLED', 'B'),
('VEHICLE_BRAND', '别克', 21, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北汽昌河', 22, 'ENABLED', 'B'),
('VEHICLE_BRAND', '宝沃', 23, 'ENABLED', 'B'),
('VEHICLE_BRAND', '比速汽车', 24, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北京', 25, 'ENABLED', 'B'),
('VEHICLE_BRAND', '宾利', 26, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北汽道达', 27, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北京清行', 28, 'ENABLED', 'B'),
('VEHICLE_BRAND', '比德文汽车', 29, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北奔重卡', 30, 'ENABLED', 'B'),
('VEHICLE_BRAND', 'BMC', 31, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北汽瑞翔', 32, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北京牌', 33, 'ENABLED', 'B'),
('VEHICLE_BRAND', '北汽黑豹', 34, 'ENABLED', 'B'),
('VEHICLE_BRAND', '百智新能源', 35, 'ENABLED', 'B'),
('VEHICLE_BRAND', '长安', 36, 'ENABLED', 'C'),
('VEHICLE_BRAND', '长安欧尚', 37, 'ENABLED', 'C'),
('VEHICLE_BRAND', '长城', 38, 'ENABLED', 'C'),
('VEHICLE_BRAND', '长安跨越', 39, 'ENABLED', 'C'),
('VEHICLE_BRAND', '长安轻型车', 40, 'ENABLED', 'C'),
('VEHICLE_BRAND', '创维汽车', 41, 'ENABLED', 'C'),
('VEHICLE_BRAND', '川交汽车', 42, 'ENABLED', 'C'),
('VEHICLE_BRAND', '长征汽车', 43, 'ENABLED', 'C'),
('VEHICLE_BRAND', '长安重汽', 44, 'ENABLED', 'C'),
('VEHICLE_BRAND', '长安深蓝', 45, 'ENABLED', 'C'),
('VEHICLE_BRAND', 'DS', 46, 'ENABLED', 'D'),
('VEHICLE_BRAND', '大众', 47, 'ENABLED', 'D'),
('VEHICLE_BRAND', '道奇', 48, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风', 49, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风风度', 50, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风风神', 51, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风风行', 52, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风小康', 53, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东南', 54, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风风光', 55, 'ENABLED', 'D'),
('VEHICLE_BRAND', '电咖', 56, 'ENABLED', 'D'),
('VEHICLE_BRAND', '大乘汽车', 57, 'ENABLED', 'D'),
('VEHICLE_BRAND', '大运', 58, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风新能源', 59, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风富康', 60, 'ENABLED', 'D'),
('VEHICLE_BRAND', '达夫/DAF', 61, 'ENABLED', 'D'),
('VEHICLE_BRAND', '大运轻卡', 62, 'ENABLED', 'D'),
('VEHICLE_BRAND', '大运重卡', 63, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风多利卡', 64, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风福瑞卡', 65, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风股份', 66, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风华神', 67, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风凯普特', 68, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风力拓', 69, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风柳汽乘龙', 70, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风商用车', 71, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东风新疆', 72, 'ENABLED', 'D'),
('VEHICLE_BRAND', '东沃', 73, 'ENABLED', 'D'),
('VEHICLE_BRAND', '电动屋', 74, 'ENABLED', 'D'),
('VEHICLE_BRAND', '菲亚特', 75, 'ENABLED', 'F'),
('VEHICLE_BRAND', '丰田', 76, 'ENABLED', 'F'),
('VEHICLE_BRAND', '福迪', 77, 'ENABLED', 'F'),
('VEHICLE_BRAND', '福汽启腾', 78, 'ENABLED', 'F'),
('VEHICLE_BRAND', '福特', 79, 'ENABLED', 'F'),
('VEHICLE_BRAND', '福田', 80, 'ENABLED', 'F'),
('VEHICLE_BRAND', '法拉利', 81, 'ENABLED', 'F'),
('VEHICLE_BRAND', '飞凡汽车', 82, 'ENABLED', 'F'),
('VEHICLE_BRAND', '飞碟奥驰', 83, 'ENABLED', 'F'),
('VEHICLE_BRAND', '飞碟缔途', 84, 'ENABLED', 'F'),
('VEHICLE_BRAND', '福田欧航', 85, 'ENABLED', 'F'),
('VEHICLE_BRAND', '观致', 86, 'ENABLED', 'G'),
('VEHICLE_BRAND', '广汽传祺', 87, 'ENABLED', 'G'),
('VEHICLE_BRAND', '广汽吉奥', 88, 'ENABLED', 'G'),
('VEHICLE_BRAND', '国金汽车', 89, 'ENABLED', 'G'),
('VEHICLE_BRAND', '广汽集团', 90, 'ENABLED', 'G'),
('VEHICLE_BRAND', '广汽新能源', 91, 'ENABLED', 'G'),
('VEHICLE_BRAND', '国机智骏', 92, 'ENABLED', 'G'),
('VEHICLE_BRAND', '高合汽车', 93, 'ENABLED', 'G'),
('VEHICLE_BRAND', '广汽埃安', 94, 'ENABLED', 'G'),
('VEHICLE_BRAND', '广汽日野', 95, 'ENABLED', 'G'),
('VEHICLE_BRAND', '哈飞', 96, 'ENABLED', 'H'),
('VEHICLE_BRAND', '哈弗', 97, 'ENABLED', 'H'),
('VEHICLE_BRAND', '海马', 98, 'ENABLED', 'H'),
('VEHICLE_BRAND', '华普', 99, 'ENABLED', 'H'),
('VEHICLE_BRAND', '华颂', 100, 'ENABLED', 'H'),
('VEHICLE_BRAND', '华泰', 101, 'ENABLED', 'H'),
('VEHICLE_BRAND', '黄海', 102, 'ENABLED', 'H'),
('VEHICLE_BRAND', '红旗', 103, 'ENABLED', 'H'),
('VEHICLE_BRAND', '华泰新能源', 104, 'ENABLED', 'H'),
('VEHICLE_BRAND', '华凯', 105, 'ENABLED', 'H'),
('VEHICLE_BRAND', '海格', 106, 'ENABLED', 'H'),
('VEHICLE_BRAND', '汉腾汽车', 107, 'ENABLED', 'H'),
('VEHICLE_BRAND', '华骐', 108, 'ENABLED', 'H'),
('VEHICLE_BRAND', '悍马', 109, 'ENABLED', 'H'),
('VEHICLE_BRAND', '红星汽车', 110, 'ENABLED', 'H'),
('VEHICLE_BRAND', '合创', 111, 'ENABLED', 'H'),
('VEHICLE_BRAND', '汉龙汽车', 112, 'ENABLED', 'H'),
('VEHICLE_BRAND', '华晨新日', 113, 'ENABLED', 'H'),
('VEHICLE_BRAND', '宏瑞汽车', 114, 'ENABLED', 'H'),
('VEHICLE_BRAND', '航天凌河', 115, 'ENABLED', 'H'),
('VEHICLE_BRAND', '湖北大运', 116, 'ENABLED', 'H'),
('VEHICLE_BRAND', '华菱', 117, 'ENABLED', 'H'),
('VEHICLE_BRAND', '鸿日', 118, 'ENABLED', 'H'),
('VEHICLE_BRAND', '恒驰', 119, 'ENABLED', 'H'),
('VEHICLE_BRAND', 'Jeep', 120, 'ENABLED', 'J'),
('VEHICLE_BRAND', '吉利汽车', 121, 'ENABLED', 'J'),
('VEHICLE_BRAND', '江淮', 122, 'ENABLED', 'J'),
('VEHICLE_BRAND', '江铃', 123, 'ENABLED', 'J'),
('VEHICLE_BRAND', '捷豹', 124, 'ENABLED', 'J'),
('VEHICLE_BRAND', '金杯', 125, 'ENABLED', 'J'),
('VEHICLE_BRAND', '江铃集团轻汽', 126, 'ENABLED', 'J'),
('VEHICLE_BRAND', '江铃集团新能源', 127, 'ENABLED', 'J'),
('VEHICLE_BRAND', '君马汽车', 128, 'ENABLED', 'J'),
('VEHICLE_BRAND', '捷途', 129, 'ENABLED', 'J'),
('VEHICLE_BRAND', '几何汽车', 130, 'ENABLED', 'J'),
('VEHICLE_BRAND', '金龙', 131, 'ENABLED', 'J'),
('VEHICLE_BRAND', '捷达', 132, 'ENABLED', 'J'),
('VEHICLE_BRAND', '极氪', 133, 'ENABLED', 'J'),
('VEHICLE_BRAND', '捷尼赛思', 134, 'ENABLED', 'J'),
('VEHICLE_BRAND', '江铃重汽', 135, 'ENABLED', 'J'),
('VEHICLE_BRAND', '卡尔森', 136, 'ENABLED', 'K'),
('VEHICLE_BRAND', '卡威', 137, 'ENABLED', 'K'),
('VEHICLE_BRAND', '开瑞', 138, 'ENABLED', 'K'),
('VEHICLE_BRAND', '凯迪拉克', 139, 'ENABLED', 'K'),
('VEHICLE_BRAND', '凯翼', 140, 'ENABLED', 'K'),
('VEHICLE_BRAND', '克莱斯勒', 141, 'ENABLED', 'K'),
('VEHICLE_BRAND', '开瑞绿卡', 142, 'ENABLED', 'K'),
('VEHICLE_BRAND', '凯马汽车', 143, 'ENABLED', 'K'),
('VEHICLE_BRAND', '雷克萨斯', 144, 'ENABLED', 'L'),
('VEHICLE_BRAND', '雷诺', 145, 'ENABLED', 'L'),
('VEHICLE_BRAND', '力帆汽车', 146, 'ENABLED', 'L'),
('VEHICLE_BRAND', '莲花汽车', 147, 'ENABLED', 'L'),
('VEHICLE_BRAND', '猎豹汽车', 148, 'ENABLED', 'L'),
('VEHICLE_BRAND', '林肯', 149, 'ENABLED', 'L'),
('VEHICLE_BRAND', '铃木', 150, 'ENABLED', 'L'),
('VEHICLE_BRAND', '陆风', 151, 'ENABLED', 'L'),
('VEHICLE_BRAND', '路虎', 152, 'ENABLED', 'L'),
('VEHICLE_BRAND', '劳斯莱斯', 153, 'ENABLED', 'L'),
('VEHICLE_BRAND', '领克', 154, 'ENABLED', 'L'),
('VEHICLE_BRAND', 'LITE', 155, 'ENABLED', 'L'),
('VEHICLE_BRAND', '兰博基尼', 156, 'ENABLED', 'L'),
('VEHICLE_BRAND', '零跑汽车', 157, 'ENABLED', 'L'),
('VEHICLE_BRAND', 'LOCAL MOTORS', 158, 'ENABLED', 'L'),
('VEHICLE_BRAND', '罗夫哈特', 159, 'ENABLED', 'L'),
('VEHICLE_BRAND', '领途汽车', 160, 'ENABLED', 'L'),
('VEHICLE_BRAND', '理想', 161, 'ENABLED', 'L'),
('VEHICLE_BRAND', '路特斯', 162, 'ENABLED', 'L'),
('VEHICLE_BRAND', '理念', 163, 'ENABLED', 'L'),
('VEHICLE_BRAND', '雷丁', 164, 'ENABLED', 'L'),
('VEHICLE_BRAND', '凌宝汽车', 165, 'ENABLED', 'L'),
('VEHICLE_BRAND', '岚图汽车', 166, 'ENABLED', 'L'),
('VEHICLE_BRAND', '力帆骏马', 167, 'ENABLED', 'L'),
('VEHICLE_BRAND', '联合卡车', 168, 'ENABLED', 'L'),
('VEHICLE_BRAND', 'LEVC', 169, 'ENABLED', 'L'),
('VEHICLE_BRAND', 'LUMMA', 170, 'ENABLED', 'L'),
('VEHICLE_BRAND', '雷达汽车', 171, 'ENABLED', 'L'),
('VEHICLE_BRAND', 'MINI', 172, 'ENABLED', 'M'),
('VEHICLE_BRAND', '马自达', 173, 'ENABLED', 'M'),
('VEHICLE_BRAND', '玛莎拉蒂', 174, 'ENABLED', 'M'),
('VEHICLE_BRAND', '名爵', 175, 'ENABLED', 'M'),
('VEHICLE_BRAND', '摩登汽车', 176, 'ENABLED', 'M'),
('VEHICLE_BRAND', '曼', 177, 'ENABLED', 'M'),
('VEHICLE_BRAND', '迈越', 178, 'ENABLED', 'M'),
('VEHICLE_BRAND', '纳智捷', 179, 'ENABLED', 'N'),
('VEHICLE_BRAND', '哪吒汽车', 180, 'ENABLED', 'N'),
('VEHICLE_BRAND', '南骏汽车', 181, 'ENABLED', 'N'),
('VEHICLE_BRAND', '讴歌', 182, 'ENABLED', 'O'),
('VEHICLE_BRAND', '欧宝', 183, 'ENABLED', 'O'),
('VEHICLE_BRAND', '欧朗', 184, 'ENABLED', 'O'),
('VEHICLE_BRAND', '欧拉', 185, 'ENABLED', 'O'),
('VEHICLE_BRAND', '欧铃汽车', 186, 'ENABLED', 'O'),
('VEHICLE_BRAND', 'Polestar极星', 187, 'ENABLED', 'P'),
('VEHICLE_BRAND', '朋克汽车', 188, 'ENABLED', 'P'),
('VEHICLE_BRAND', '奇瑞', 189, 'ENABLED', 'Q'),
('VEHICLE_BRAND', '启辰', 190, 'ENABLED', 'Q'),
('VEHICLE_BRAND', '起亚', 191, 'ENABLED', 'Q'),
('VEHICLE_BRAND', '全球鹰', 192, 'ENABLED', 'Q'),
('VEHICLE_BRAND', '庆铃汽车', 193, 'ENABLED', 'Q'),
('VEHICLE_BRAND', '前途', 194, 'ENABLED', 'Q'),
('VEHICLE_BRAND', '乔治·巴顿', 195, 'ENABLED', 'Q'),
('VEHICLE_BRAND', '骐铃汽车', 196, 'ENABLED', 'Q'),
('VEHICLE_BRAND', '青岛解放', 197, 'ENABLED', 'Q'),
('VEHICLE_BRAND', '瑞麒', 198, 'ENABLED', 'R'),
('VEHICLE_BRAND', '日产', 199, 'ENABLED', 'R'),
('VEHICLE_BRAND', '荣威', 200, 'ENABLED', 'R'),
('VEHICLE_BRAND', '如虎', 201, 'ENABLED', 'R'),
('VEHICLE_BRAND', '睿蓝汽车', 202, 'ENABLED', 'R'),
('VEHICLE_BRAND', 'RAM', 203, 'ENABLED', 'R'),
('VEHICLE_BRAND', 'smart', 204, 'ENABLED', 'S'),
('VEHICLE_BRAND', '三菱', 205, 'ENABLED', 'S'),
('VEHICLE_BRAND', '上汽大通MAXUS', 206, 'ENABLED', 'S'),
('VEHICLE_BRAND', '双环', 207, 'ENABLED', 'S'),
('VEHICLE_BRAND', '双龙', 208, 'ENABLED', 'S'),
('VEHICLE_BRAND', '斯巴鲁', 209, 'ENABLED', 'S'),
('VEHICLE_BRAND', '斯柯达', 210, 'ENABLED', 'S'),
('VEHICLE_BRAND', 'SWM斯威汽车', 211, 'ENABLED', 'S'),
('VEHICLE_BRAND', 'SRM鑫源', 212, 'ENABLED', 'S'),
('VEHICLE_BRAND', '思铭', 213, 'ENABLED', 'S'),
('VEHICLE_BRAND', '思皓', 214, 'ENABLED', 'S'),
('VEHICLE_BRAND', 'SERES赛力斯', 215, 'ENABLED', 'S'),
('VEHICLE_BRAND', '三环十通', 216, 'ENABLED', 'S'),
('VEHICLE_BRAND', '三龙龙江', 217, 'ENABLED', 'S'),
('VEHICLE_BRAND', '三一集团', 218, 'ENABLED', 'S'),
('VEHICLE_BRAND', '陕汽轻卡', 219, 'ENABLED', 'S'),
('VEHICLE_BRAND', '陕汽商用车', 220, 'ENABLED', 'S'),
('VEHICLE_BRAND', '陕汽重卡', 221, 'ENABLED', 'S'),
('VEHICLE_BRAND', '上汽红岩', 222, 'ENABLED', 'S'),
('VEHICLE_BRAND', '上汽跃进', 223, 'ENABLED', 'S'),
('VEHICLE_BRAND', '时代汽车（原福田时代）', 224, 'ENABLED', 'S'),
('VEHICLE_BRAND', '时风', 225, 'ENABLED', 'S'),
('VEHICLE_BRAND', '时骏', 226, 'ENABLED', 'S'),
('VEHICLE_BRAND', '斯堪尼亚', 227, 'ENABLED', 'S'),
('VEHICLE_BRAND', '特斯拉', 228, 'ENABLED', 'T'),
('VEHICLE_BRAND', '腾势', 229, 'ENABLED', 'T'),
('VEHICLE_BRAND', '泰卡特', 230, 'ENABLED', 'T'),
('VEHICLE_BRAND', '天际汽车', 231, 'ENABLED', 'T'),
('VEHICLE_BRAND', '坦克', 232, 'ENABLED', 'T'),
('VEHICLE_BRAND', '威麟', 233, 'ENABLED', 'W'),
('VEHICLE_BRAND', '潍柴英致', 234, 'ENABLED', 'W'),
('VEHICLE_BRAND', '沃尔沃', 235, 'ENABLED', 'W'),
('VEHICLE_BRAND', '五菱汽车', 236, 'ENABLED', 'W'),
('VEHICLE_BRAND', '五十铃', 237, 'ENABLED', 'W'),
('VEHICLE_BRAND', '魏牌（WEY）', 238, 'ENABLED', 'W'),
('VEHICLE_BRAND', '蔚来', 239, 'ENABLED', 'W'),
('VEHICLE_BRAND', '威马汽车', 240, 'ENABLED', 'W'),
('VEHICLE_BRAND', '现代', 241, 'ENABLED', 'X'),
('VEHICLE_BRAND', '雪佛兰', 242, 'ENABLED', 'X'),
('VEHICLE_BRAND', '雪铁龙', 243, 'ENABLED', 'X'),
('VEHICLE_BRAND', '新凯', 244, 'ENABLED', 'X'),
('VEHICLE_BRAND', '新特汽车', 245, 'ENABLED', 'X'),
('VEHICLE_BRAND', '小鹏汽车', 246, 'ENABLED', 'X'),
('VEHICLE_BRAND', '星途', 247, 'ENABLED', 'X'),
('VEHICLE_BRAND', '现代商用车 （原四川现代）', 248, 'ENABLED', 'X'),
('VEHICLE_BRAND', '徐工重卡', 249, 'ENABLED', 'X'),
('VEHICLE_BRAND', '小虎', 250, 'ENABLED', 'X'),
('VEHICLE_BRAND', '野马汽车', 251, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '一汽', 252, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '英菲尼迪', 253, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '驭胜', 254, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '云度', 255, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '裕路', 256, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '御捷', 257, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '云雀汽车', 258, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '一汽凌河', 259, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '远程汽车', 260, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '一汽解放', 261, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '一汽解放轻卡', 262, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '一汽柳特', 263, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '一汽通用', 264, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '依维柯', 265, 'ENABLED', 'Y'),
('VEHICLE_BRAND', '中华', 266, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '中兴', 267, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '众泰', 268, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '知豆', 269, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '之诺', 270, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '中国重汽VGV', 271, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '中国重汽成都商用车', 272, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '重汽HOWO轻卡', 273, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '重汽豪瀚', 274, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '重汽豪曼', 275, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '重汽豪沃（HOWO)', 276, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '重汽汕德卡', 277, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '重汽斯太尔', 278, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '智己汽车', 279, 'ENABLED', 'Z'),
('VEHICLE_BRAND', '自游家', 280, 'ENABLED', 'Z');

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

-- admin 用户密码为 BCrypt(admin123)
INSERT INTO `user` (`username`, `email`, `password`, `phone`, `real_name`, `status`) VALUES
('admin', 'admin@example.com', '$2a$10$xOiq0HbnZgP/0vO3XMUqzujFkA6Rx1bmsbtcHMI.WmiqAU8LibVGy', '13800000000', '系统管理员', 1);

INSERT INTO `user_role` (`user_id`, `role_id`) VALUES (1, 5);

INSERT INTO `user` (`username`, `email`, `password`, `phone`, `real_name`, `status`) VALUES
('dispatcher', 'dispatcher@example.com',
 '$2a$10$tRbGvdiWK.72JRbBlUYmB.3K2h44sbb20U3qKWrAeggv0.lbqUhzW',
 '13800000001', '调度员演示', 1);
INSERT INTO `user_role` (`user_id`, `role_id`) VALUES (2, 2);

INSERT INTO `rescue_vehicle`
(`plate_no`, `vehicle_type`, `color`, `equipment`, `longitude`, `latitude`, `status`, `remark`) VALUES
('粤B·救援01', 'TOW', '黄', '拖车绳', 114.0578680, 22.5430990, 'IDLE', '深圳市民中心附近'),
('粤B·救援02', 'TOW', '白', '液压绞盘', 114.0859470, 22.5470000, 'IDLE', '稍偏东'),
('粤B·救援03', 'CLEARANCE', '蓝', '清障设备', 114.0300000, 22.5400000, 'IDLE', '稍偏西'),
('粤B·救援04', 'TOW', '红', NULL, 114.0578680, 22.5430990, 'OFFLINE', '离线样例');

INSERT INTO `district` (`name`, `code`, `fence_json`, `status`, `remark`) VALUES
('福田中心片区', 'FT-CENTER',
 '[{"lng":114.040,"lat":22.530},{"lng":114.080,"lat":22.530},{"lng":114.080,"lat":22.560},{"lng":114.040,"lat":22.560}]',
 'ENABLED', '市民中心一带'),
('南山前海片区', 'NS-QIANHAI',
 '[{"lng":113.980,"lat":22.500},{"lng":114.020,"lat":22.500},{"lng":114.020,"lat":22.540},{"lng":113.980,"lat":22.540}]',
 'ENABLED', '前海样例');

UPDATE `rescue_vehicle` SET `district_id` = 1 WHERE `plate_no` IN ('粤B·救援01', '粤B·救援02');

INSERT INTO `user` (`username`, `email`, `password`, `phone`, `real_name`, `status`) VALUES
('towdriver', 'tow@example.com',
 '$2a$10$tRbGvdiWK.72JRbBlUYmB.3K2h44sbb20U3qKWrAeggv0.lbqUhzW',
 '13800000002', '施救员演示', 1);
INSERT INTO `user_role` (`user_id`, `role_id`) VALUES (3, 3);

INSERT INTO `duty_schedule`
(`duty_date`, `start_time`, `end_time`, `user_id`, `role_type`, `district_id`, `vehicle_id`, `remark`) VALUES
(CURDATE(), CONCAT(CURDATE(), ' 08:00:00'), CONCAT(CURDATE(), ' 18:00:00'),
 2, 'DISPATCHER', 1, NULL, '调度白班样例'),
(CURDATE(), CONCAT(CURDATE(), ' 08:00:00'), CONCAT(CURDATE(), ' 18:00:00'),
 3, 'TOW_DRIVER', 1, 1, '施救白班样例');

INSERT INTO `user` (`username`, `email`, `password`, `phone`, `real_name`, `status`) VALUES
('parkingadmin', 'parking@example.com',
 '$2a$10$tRbGvdiWK.72JRbBlUYmB.3K2h44sbb20U3qKWrAeggv0.lbqUhzW',
 '13800000004', '停车场演示', 1);
INSERT INTO `user_role` (`user_id`, `role_id`)
SELECT id, 4 FROM `user` WHERE username = 'parkingadmin';

INSERT INTO `user` (`username`, `email`, `password`, `phone`, `real_name`, `status`) VALUES
('trafficpolice', 'police@example.com',
 '$2a$10$tRbGvdiWK.72JRbBlUYmB.3K2h44sbb20U3qKWrAeggv0.lbqUhzW',
 '13800000003', '交警演示', 1);
INSERT INTO `user_role` (`user_id`, `role_id`)
SELECT id, 1 FROM `user` WHERE username = 'trafficpolice';

INSERT INTO `parking_lot` (`name`, `code`, `address`, `contact_name`, `contact_phone`, `status`, `remark`) VALUES
('福田扣留场', 'PK-FT-01', '深圳市福田区示例路1号', '张管', '13900000001', 'ENABLED', '主场'),
('南山扣留场', 'PK-NS-01', '深圳市南山区示例路2号', '李管', '13900000002', 'ENABLED', NULL),
('罗湖备用场', 'PK-LH-00', '深圳市罗湖区示例路3号', NULL, NULL, 'DISABLED', '禁用样例');

INSERT INTO `parking_area` (`parking_lot_id`, `name`, `status`) VALUES
(1, 'A区', 'ENABLED'),
(1, 'B区', 'ENABLED'),
(2, 'A区', 'ENABLED');

INSERT INTO `detained_vehicle`
(`detain_no`, `entry_no`, `plate_no`, `vehicle_type`, `parking_lot_id`, `parking_area_id`, `dispatch_order_id`, `detain_dept`, `status`,
 `in_time`, `out_time`, `cleared_at`, `operator_in_id`, `operator_out_id`, `remark`) VALUES
('DV202609070001', '20260907000001', '粤B·扣留01', '小型车', 1, 1, NULL, '福田交警大队', 'IN_YARD',
 NOW(), NULL, NULL, 1, NULL, '在库样例'),
('DV202609070002', '20260907000002', '粤B·扣留02', '货车', 1, 1, NULL, '南山交警大队', 'OUT',
 DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY), NULL, 1, 1, '已出库样例');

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
