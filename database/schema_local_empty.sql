-- 只创建本系统空表，不写入任何数据。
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
