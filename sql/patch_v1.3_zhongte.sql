-- ============================================================
-- v1.3 补丁：新增“中国特色社会主义”任课关系与评价任务（张耀文）
--             并清空已有参评数据，回到全员未评状态
-- 执行前提：eval_sys 已按 init.sql 建好，班级/教师已灌入
-- ============================================================
USE eval_sys;
SET NAMES utf8mb4;

-- 1. 补 4 条任课关系（中特 → 张耀文），已存在则跳过
INSERT INTO teaching (term_id, class_id, teacher_id, course_name, status)
SELECT t.id, c.id, u.id, '中国特色社会主义', 1
FROM eval_term t
JOIN sys_class c
JOIN sys_user u ON u.username = 'T07'
WHERE t.name = '2026-2027学年第一学期'
  AND NOT EXISTS (
    SELECT 1 FROM teaching g
    WHERE g.term_id = t.id AND g.class_id = c.id AND g.course_name = '中国特色社会主义'
  );

-- 2. 为新增的任课关系建评价任务（已存在则跳过）
INSERT INTO eval_task (term_id, teaching_id, class_id, teacher_id, start_time, end_time, anonymous, status, created_by)
SELECT g.term_id, g.id, g.class_id, g.teacher_id, '2026-12-01 00:00:00', '2027-01-20 23:59:00', 1, 1,
       (SELECT id FROM sys_user WHERE username = 'admin')
FROM teaching g
WHERE g.course_name = '中国特色社会主义'
  AND NOT EXISTS (SELECT 1 FROM eval_task t WHERE t.teaching_id = g.id);

-- 3. 清空参评数据，回到“全员未评分”
DELETE FROM eval_answer;
DELETE FROM eval_score;
DELETE FROM eval_record;
DELETE FROM eval_submit_log;