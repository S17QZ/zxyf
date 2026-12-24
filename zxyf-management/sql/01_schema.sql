-- ZXYF 人事管理平台数据库结构（MySQL 8.0）
--
-- 用途：首次部署时创建数据库与全部业务表（幂等，不会删除已有数据）。
-- 用法：mysql -h 127.0.0.1 -u root -p < sql/01_schema.sql
--       （或在 MySQL 客户端中 SOURCE 本文件）
--
-- 表：department / emp / emp_work_experience / clazz / student / operate_log
-- 不包含演示数据；演示数据见 02_seed_demo_data.sql。

CREATE DATABASE IF NOT EXISTS `zxyf`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;
USE `zxyf`;
SET NAMES utf8mb4;


CREATE TABLE IF NOT EXISTS `clazz` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '班级ID',
  `name` varchar(30) NOT NULL COMMENT '班级名称',
  `room` varchar(20) DEFAULT NULL COMMENT '教室',
  `begin_date` date NOT NULL COMMENT '开班日期',
  `end_date` date NOT NULL COMMENT '结课日期',
  `master_id` bigint DEFAULT NULL COMMENT '班主任（emp.id）',
  `subject` tinyint DEFAULT NULL COMMENT '学科：1 Java 2 大数据 3 前端 4 Python 5 人工智能 6 C++ 7 PHP 8 Go 9 软件测试',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
  PRIMARY KEY (`id`),
  KEY `idx_clazz_begin_date` (`begin_date`),
  KEY `idx_clazz_master_id` (`master_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='班级表';
CREATE TABLE IF NOT EXISTS `department` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `department_name` varchar(20) NOT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_department_name` (`department_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `emp` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(20) NOT NULL,
  `name` varchar(10) NOT NULL,
  `gender` enum('男','女') NOT NULL,
  `phone` char(11) NOT NULL,
  `password` varchar(100) DEFAULT NULL COMMENT '登录密码：BCrypt 哈希（兼容历史明文）',
  `position` varchar(50) DEFAULT NULL,
  `salary` decimal(10,2) DEFAULT NULL,
  `avatar` varchar(255) DEFAULT NULL,
  `entry_date` date DEFAULT NULL,
  `department_id` bigint DEFAULT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_emp_username` (`username`),
  UNIQUE KEY `uk_emp_phone` (`phone`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `emp_work_experience` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `emp_id` bigint NOT NULL,
  `start_date` date NOT NULL,
  `end_date` date DEFAULT NULL,
  `company_name` varchar(100) NOT NULL,
  `position` varchar(50) NOT NULL,
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE IF NOT EXISTS `operate_log` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '日志ID',
  `operate_emp_id` bigint DEFAULT NULL COMMENT '操作员工ID（emp.id）',
  `operate_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '操作时间',
  `class_name` varchar(200) NOT NULL COMMENT '操作类名',
  `method_name` varchar(100) NOT NULL COMMENT '操作方法名',
  `method_params` text COMMENT '方法参数',
  `return_value` text COMMENT '返回值',
  `cost_time` bigint NOT NULL DEFAULT '0' COMMENT '耗时（毫秒）',
  PRIMARY KEY (`id`),
  KEY `idx_operate_log_time` (`operate_time`),
  KEY `idx_operate_log_emp` (`operate_emp_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='操作日志表';
CREATE TABLE IF NOT EXISTS `student` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '学员ID',
  `name` varchar(20) NOT NULL COMMENT '姓名',
  `no` varchar(20) NOT NULL COMMENT '学号',
  `gender` tinyint NOT NULL COMMENT '性别：1 男 / 2 女',
  `phone` varchar(11) NOT NULL COMMENT '手机号',
  `degree` tinyint DEFAULT NULL COMMENT '学历：1 初中 2 高中 3 大专 4 本科 5 硕士 6 博士',
  `id_card` varchar(18) DEFAULT NULL COMMENT '身份证号',
  `is_college` tinyint NOT NULL DEFAULT '0' COMMENT '是否毕业院校：0 否 / 1 是',
  `address` varchar(100) DEFAULT NULL COMMENT '住址',
  `graduation_date` date DEFAULT NULL COMMENT '毕业日期',
  `violation_count` int NOT NULL DEFAULT '0' COMMENT '违纪次数',
  `violation_score` int NOT NULL DEFAULT '0' COMMENT '违纪扣分',
  `clazz_id` bigint DEFAULT NULL COMMENT '所属班级（clazz.id）',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最后修改时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_student_no` (`no`),
  KEY `idx_student_clazz_id` (`clazz_id`),
  KEY `idx_student_name` (`name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学员表';
