-- ============================================================
-- 学生评教系统 建表脚本 v1.1
-- 依据《铭扬学校任课教师教学情况调查问卷》调整：
--   1. 指标改为问卷 20 道原题，按 7 个维度分类
--   2. 记录表增加总体满意度、值得肯定项、需要改进项
--   3. 新增开放题回答表 eval_answer
-- 适用：MySQL 8.0
-- ============================================================

CREATE DATABASE IF NOT EXISTS eval_sys
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE eval_sys;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS sys_user;
CREATE TABLE sys_user (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  username   VARCHAR(32)     NOT NULL COMMENT '学号或工号',
  password   VARCHAR(100)    NOT NULL COMMENT 'BCrypt 密文',
  real_name  VARCHAR(32)     NOT NULL COMMENT '姓名',
  role       TINYINT         NOT NULL DEFAULT 1 COMMENT '1学生 2教师 3管理员',
  class_id   BIGINT UNSIGNED NULL COMMENT '学生所属班级',
  phone      VARCHAR(20)     NULL COMMENT '联系方式',
  status     TINYINT         NOT NULL DEFAULT 1 COMMENT '1正常 0停用',
  session_id VARCHAR(64)     NULL COMMENT '当前有效会话，用于单设备登录',
  session_time DATETIME      NULL COMMENT '最近登录时间',
  PRIMARY KEY (id),
  UNIQUE KEY uk_username (username),
  KEY idx_class (class_id),
  KEY idx_role (role)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

DROP TABLE IF EXISTS sys_class;
CREATE TABLE sys_class (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  grade           VARCHAR(8)      NOT NULL COMMENT '入学年级',
  name            VARCHAR(32)     NOT NULL COMMENT '班级名称',
  head_teacher_id BIGINT UNSIGNED NULL COMMENT '班主任',
  status          TINYINT         NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uk_class_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='班级表';

DROP TABLE IF EXISTS teaching;
CREATE TABLE teaching (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  term_id     BIGINT UNSIGNED NOT NULL COMMENT '评教周期',
  class_id    BIGINT UNSIGNED NOT NULL COMMENT '班级',
  teacher_id  BIGINT UNSIGNED NOT NULL COMMENT '任课教师',
  course_name VARCHAR(64)     NOT NULL COMMENT '学科/课程',
  status      TINYINT         NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uk_teaching (term_id, class_id, teacher_id, course_name),
  KEY idx_teaching_teacher (teacher_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='任课关系表';

DROP TABLE IF EXISTS eval_term;
CREATE TABLE eval_term (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  name       VARCHAR(64) NOT NULL COMMENT '学期名称',
  start_date DATE        NOT NULL,
  end_date   DATE        NOT NULL,
  status     TINYINT     NOT NULL DEFAULT 1 COMMENT '0未开始 1进行中 2已结束',
  PRIMARY KEY (id),
  UNIQUE KEY uk_term_name (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评教周期表';

DROP TABLE IF EXISTS eval_task;
CREATE TABLE eval_task (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  term_id     BIGINT UNSIGNED NOT NULL,
  teaching_id BIGINT UNSIGNED NOT NULL,
  class_id    BIGINT UNSIGNED NOT NULL COMMENT '冗余，便于统计',
  teacher_id  BIGINT UNSIGNED NOT NULL COMMENT '冗余，便于统计',
  start_time  DATETIME        NOT NULL,
  end_time    DATETIME        NOT NULL,
  anonymous   TINYINT         NOT NULL DEFAULT 1,
  status      TINYINT         NOT NULL DEFAULT 0 COMMENT '0草稿 1进行中 2已结束 3已归档',
  created_by  BIGINT UNSIGNED NOT NULL,
  created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_task_status (status, end_time),
  KEY idx_task_class (class_id),
  KEY idx_task_teacher (teacher_id),
  KEY idx_task_teaching (teaching_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价任务表';

DROP TABLE IF EXISTS eval_indicator;
CREATE TABLE eval_indicator (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  term_id     BIGINT UNSIGNED NOT NULL,
  category    VARCHAR(32)     NOT NULL COMMENT '维度：教学规范/教学内容/教学组织/课堂管理/师德师风/作业辅导/教学效果',
  question_no INT             NOT NULL COMMENT '问卷题号 1-20',
  name        VARCHAR(200)    NOT NULL COMMENT '题干',
  weight      INT             NOT NULL DEFAULT 0 COMMENT '权重百分比，0 表示等权',
  max_score   DECIMAL(3,1)    NOT NULL DEFAULT 5.0 COMMENT '单项满分',
  sort        INT             NOT NULL DEFAULT 0,
  status      TINYINT         NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  UNIQUE KEY uk_indicator (term_id, question_no),
  KEY idx_indicator_term (term_id, sort)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价指标表（问卷题目）';

DROP TABLE IF EXISTS eval_submit_log;
CREATE TABLE eval_submit_log (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  task_id     BIGINT UNSIGNED NOT NULL,
  student_id  BIGINT UNSIGNED NOT NULL,
  submit_time DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_submit (task_id, student_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='提交登记表（判重）';

DROP TABLE IF EXISTS eval_record;
CREATE TABLE eval_record (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  task_id      BIGINT UNSIGNED NOT NULL,
  student_id   BIGINT UNSIGNED NULL COMMENT '评价学生，仅教务端可见',
  batch_no     VARCHAR(20)     NOT NULL COMMENT '任务ID+提交分钟',
  total_score  DECIMAL(4,1)    NOT NULL COMMENT '20题均分换算百分制',
  overall      INT             NOT NULL DEFAULT 0 COMMENT '总体满意度 1-5',
  tags_good    VARCHAR(200)    NULL COMMENT '值得肯定的方面，逗号分隔',
  tags_improve VARCHAR(200)    NULL COMMENT '需要改进的方面，逗号分隔',
  submit_time  DATETIME        NOT NULL COMMENT '截断到分钟',
  status       TINYINT         NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  KEY idx_record_task (task_id, status),
  KEY idx_record_student (student_id),
  KEY idx_record_batch (batch_no)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价记录表（不含身份）';

DROP TABLE IF EXISTS eval_score;
CREATE TABLE eval_score (
  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  record_id    BIGINT UNSIGNED NOT NULL,
  indicator_id BIGINT UNSIGNED NOT NULL,
  score        DECIMAL(3,1)    NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_score (record_id, indicator_id),
  KEY idx_score_indicator (indicator_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='评价明细表';

DROP TABLE IF EXISTS eval_answer;
CREATE TABLE eval_answer (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  record_id   BIGINT UNSIGNED NOT NULL,
  question_no INT             NOT NULL COMMENT '开放题编号 101-104',
  answer_text VARCHAR(1000)   NULL,
  PRIMARY KEY (id),
  KEY idx_answer_record (record_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='开放题回答表';

DROP TABLE IF EXISTS sys_oper_log;
CREATE TABLE sys_oper_log (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_id    BIGINT UNSIGNED NOT NULL,
  action     VARCHAR(64)     NOT NULL,
  target     VARCHAR(128)    NULL,
  created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_log_user (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志表';

SET FOREIGN_KEY_CHECKS = 1;

-- 统计视图：有效份数少于 5 份时均分返回 NULL，前端显示“样本不足”
CREATE OR REPLACE VIEW v_task_stat AS
SELECT t.id AS task_id, t.class_id, t.teacher_id,
       COUNT(r.id) AS valid_count,
       CASE WHEN COUNT(r.id) >= 5 THEN ROUND(AVG(r.total_score),1) ELSE NULL END AS avg_score,
       CASE WHEN COUNT(r.id) >= 5 THEN ROUND(AVG(r.overall),2) ELSE NULL END AS avg_overall
FROM eval_task t
LEFT JOIN eval_record r ON r.task_id = t.id AND r.status = 1
GROUP BY t.id, t.class_id, t.teacher_id;

CREATE OR REPLACE VIEW v_indicator_stat AS
SELECT r.task_id, s.indicator_id,
       COUNT(s.id) AS valid_count,
       CASE WHEN COUNT(s.id) >= 5 THEN ROUND(AVG(s.score),2) ELSE NULL END AS avg_score
FROM eval_score s
JOIN eval_record r ON r.id = s.record_id AND r.status = 1
GROUP BY r.task_id, s.indicator_id;