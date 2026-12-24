-- ZXYF 人事管理平台演示数据（MySQL 8.0）
--
-- 适用：使用 01_schema.sql 初始化后导入演示数据。
-- 用法：mysql -h 127.0.0.1 -u root -p zxyf < sql/02_seed_demo_data.sql
--
-- 内容：15 个部门、15 名员工（默认登录密码 123456，BCrypt 哈希）、17 段工作经历、
--       3 个班级、8 名学员；operate_log 不预置数据。
-- 幂等：使用 INSERT IGNORE，重复执行不会覆盖或重复插入已有记录。
-- 说明：均为本地开发演示用虚构数据，请勿直接用于生产环境。

SET NAMES utf8mb4;
USE `zxyf`;


-- department
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (1,'研发部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (2,'教研部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (3,'市场部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (4,'人事部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (5,'财务部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (6,'运维部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (7,'产品部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (8,'设计部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (9,'测试部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (10,'客服部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (11,'培训部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (12,'招生部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (13,'行政部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (14,'咨询部','2026-12-22 10:31:40','2026-12-22 10:31:40');
INSERT IGNORE INTO `department` (`id`, `department_name`, `create_time`, `update_time`) VALUES (15,'运营部','2026-12-22 10:31:40','2026-12-22 10:31:40');

-- emp
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (1,'zhangmin','赵敏','女','13800000001','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','班主任',8500.00,NULL,'2022-03-15',1,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (2,'zhangwuji','张无忌','男','13800000002','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','讲师',8000.00,'https://web-framework.oss-cn-hangzhou.aliyuncs.com/2022-09-02-00-27-53B.jpg','2015-01-01',2,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (3,'lihong','李红','女','13800000003','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','市场专员',6800.00,NULL,'2023-02-10',3,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (4,'chenhao','陈浩','男','13800000004','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','招聘专员',7200.00,NULL,'2022-11-21',4,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (5,'yangjing','杨静','女','13800000005','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','会计',7800.00,NULL,'2020-09-07',5,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (6,'liujun','刘军','男','13800000006','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','运维工程师',10500.00,NULL,'2021-04-12',6,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (7,'sunlei','孙磊','男','13800000007','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','产品经理',12000.00,NULL,'2022-06-20',7,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (8,'zhouyu','周宇','女','13800000008','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','设计师',9000.00,NULL,'2023-08-01',8,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (9,'wufang','吴芳','女','13800000009','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','测试工程师',9800.00,NULL,'2021-12-06',9,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (10,'zhengkai','郑凯','男','13800000010','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','客服专员',6500.00,NULL,'2024-01-15',10,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (11,'xutao','徐涛','男','13800000011','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','培训讲师',8800.00,NULL,'2022-05-09',11,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (12,'gaoyan','高燕','女','13800000012','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','招生顾问',7000.00,NULL,'2023-04-18',12,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (13,'heping','何平','男','13800000013','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','行政专员',6200.00,NULL,'2020-10-26',13,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (14,'linna','林娜','女','13800000014','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','课程顾问',7500.00,NULL,'2024-03-04',14,'2026-12-22 10:31:40','2026-12-23 18:18:56');
INSERT IGNORE INTO `emp` (`id`, `username`, `name`, `gender`, `phone`, `password`, `position`, `salary`, `avatar`, `entry_date`, `department_id`, `create_time`, `update_time`) VALUES (15,'tangjun','唐军','男','13800000015','$2a$10$p1XOxZtE/iOGW4PfOabAsOz15PYnZWxYxYugY9o7r98oFUbrqcJMK','运营专员',8200.00,NULL,'2022-09-12',15,'2026-12-22 10:31:40','2026-12-23 18:18:56');

-- emp_work_experience
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (1,1,'2019-01-01','2022-02-28','北京启程教育科技有限公司','教学助理','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (3,3,'2020-07-01','2023-01-31','杭州星辰文化传媒有限公司','市场专员','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (4,4,'2019-05-01','2022-10-31','广州恒信人力资源有限公司','招聘助理','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (5,5,'2017-08-01','2020-08-20','深圳诚信财务咨询有限公司','出纳','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (6,6,'2018-11-01','2021-03-31','南京云网信息技术有限公司','网络工程师','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (7,7,'2019-06-01','2022-05-31','苏州智创软件有限公司','产品助理','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (8,8,'2020-02-01','2023-07-15','成都木棉设计有限公司','平面设计师','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (9,9,'2018-09-01','2021-11-30','武汉优测科技有限公司','软件测试员','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (10,10,'2021-04-01','2023-12-31','重庆安达服务有限公司','客户专员','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (11,11,'2019-03-01','2022-04-30','天津知行培训学校','培训助教','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (12,12,'2020-06-01','2023-03-31','西安远航教育咨询有限公司','招生专员','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (13,13,'2017-10-01','2020-09-30','济南明德企业服务有限公司','行政助理','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (14,14,'2021-01-01','2024-02-15','长沙新知教育咨询有限公司','课程顾问','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (15,15,'2019-07-01','2022-08-31','青岛海星网络科技有限公司','内容运营','2026-12-22 10:31:40');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (61,2,'2012-07-01','2015-06-20','中软国际股份有限公司','java开发','2026-12-23 10:01:00');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (62,2,'2015-07-01','2019-03-03','百度科技股份有限公司','java开发','2026-12-23 10:01:00');
INSERT IGNORE INTO `emp_work_experience` (`id`, `emp_id`, `start_date`, `end_date`, `company_name`, `position`, `create_time`) VALUES (63,2,'2019-03-15','2023-03-01','阿里巴巴科技股份有限公司','架构师','2026-12-23 10:01:01');

-- clazz
INSERT IGNORE INTO `clazz` (`id`, `name`, `room`, `begin_date`, `end_date`, `master_id`, `subject`, `create_time`, `update_time`) VALUES (1,'JavaEE就业166期','101','2026-11-01','2027-05-01',2,1,'2026-12-23 18:47:56','2026-12-23 18:47:56');
INSERT IGNORE INTO `clazz` (`id`, `name`, `room`, `begin_date`, `end_date`, `master_id`, `subject`, `create_time`, `update_time`) VALUES (2,'黄埔四期','209','2027-01-10','2027-07-10',1,2,'2026-12-23 18:47:56','2026-12-23 18:47:56');
INSERT IGNORE INTO `clazz` (`id`, `name`, `room`, `begin_date`, `end_date`, `master_id`, `subject`, `create_time`, `update_time`) VALUES (3,'前端就业101期','305','2026-06-01','2026-11-30',1,3,'2026-12-23 18:47:56','2026-12-23 18:47:56');

-- student
INSERT IGNORE INTO `student` (`id`, `name`, `no`, `gender`, `phone`, `degree`, `id_card`, `is_college`, `address`, `graduation_date`, `violation_count`, `violation_score`, `clazz_id`, `create_time`, `update_time`) VALUES (1,'张三','2026001001',1,'13800000001',4,'110101200001010011',1,'北京市海淀区中关村大街1号','2022-07-01',0,0,1,'2026-12-23 18:47:56','2026-12-23 18:47:56');
INSERT IGNORE INTO `student` (`id`, `name`, `no`, `gender`, `phone`, `degree`, `id_card`, `is_college`, `address`, `graduation_date`, `violation_count`, `violation_score`, `clazz_id`, `create_time`, `update_time`) VALUES (2,'李四','2026001002',1,'13800000002',3,'110101200002020022',1,'北京市昌平区回龙观东大街2号','2021-07-01',1,2,1,'2026-12-23 18:47:56','2026-12-23 18:47:56');
INSERT IGNORE INTO `student` (`id`, `name`, `no`, `gender`, `phone`, `degree`, `id_card`, `is_college`, `address`, `graduation_date`, `violation_count`, `violation_score`, `clazz_id`, `create_time`, `update_time`) VALUES (3,'王五','2026001003',2,'13800000003',4,'110101200003030033',0,'河北省石家庄市长安区3号','2023-06-30',0,0,2,'2026-12-23 18:47:56','2026-12-23 18:47:56');
INSERT IGNORE INTO `student` (`id`, `name`, `no`, `gender`, `phone`, `degree`, `id_card`, `is_college`, `address`, `graduation_date`, `violation_count`, `violation_score`, `clazz_id`, `create_time`, `update_time`) VALUES (4,'赵六','2026001004',2,'13800000004',2,'110101200004040044',1,'河南省郑州市金水区4号','2020-07-01',0,0,2,'2026-12-23 18:47:56','2026-12-23 18:47:56');
INSERT IGNORE INTO `student` (`id`, `name`, `no`, `gender`, `phone`, `degree`, `id_card`, `is_college`, `address`, `graduation_date`, `violation_count`, `violation_score`, `clazz_id`, `create_time`, `update_time`) VALUES (5,'钱七','2026001005',1,'13800000005',5,'110101200005050055',1,'江苏省南京市鼓楼区5号','2024-06-30',1,3,3,'2026-12-23 18:47:56','2026-12-23 18:47:56');
INSERT IGNORE INTO `student` (`id`, `name`, `no`, `gender`, `phone`, `degree`, `id_card`, `is_college`, `address`, `graduation_date`, `violation_count`, `violation_score`, `clazz_id`, `create_time`, `update_time`) VALUES (6,'孙八','2026001006',1,'13800000006',4,'110101200006060066',0,'浙江省杭州市西湖区6号','2022-06-30',0,0,1,'2026-12-23 18:47:56','2026-12-23 18:47:56');
INSERT IGNORE INTO `student` (`id`, `name`, `no`, `gender`, `phone`, `degree`, `id_card`, `is_college`, `address`, `graduation_date`, `violation_count`, `violation_score`, `clazz_id`, `create_time`, `update_time`) VALUES (7,'周九','2026001007',2,'13800000007',3,'110101200007070077',1,'四川省成都市武侯区7号','2021-06-30',2,8,3,'2026-12-23 18:47:56','2026-12-23 18:47:56');
INSERT IGNORE INTO `student` (`id`, `name`, `no`, `gender`, `phone`, `degree`, `id_card`, `is_college`, `address`, `graduation_date`, `violation_count`, `violation_score`, `clazz_id`, `create_time`, `update_time`) VALUES (8,'吴十','2026001008',1,'13800000008',1,'110101200008080088',0,'湖北省武汉市洪山区8号','2019-06-30',1,1,NULL,'2026-12-23 18:47:56','2026-12-24 19:01:49');
