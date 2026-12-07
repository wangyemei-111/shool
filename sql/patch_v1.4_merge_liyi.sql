-- ============================================================
-- v1.4 补丁：张耀文的“礼仪”与“中国特色社会主义”合并为一条任务
--             课程名保留“礼仪”，删除独立的“中特”任课关系与任务
-- ============================================================
USE eval_sys;
SET NAMES utf8mb4;

-- 若已有学生评过中特，先清掉这部分数据，避免脏数据残留
DELETE s FROM eval_submit_log s
JOIN eval_task t ON t.id = s.task_id
JOIN teaching g ON g.id = t.teaching_id
WHERE g.course_name = '中国特色社会主义';

DELETE a FROM eval_answer a
JOIN eval_record r ON r.id = a.record_id
JOIN eval_task t ON t.id = r.task_id
JOIN teaching g ON g.id = t.teaching_id
WHERE g.course_name = '中国特色社会主义';

DELETE sc FROM eval_score sc
JOIN eval_record r ON r.id = sc.record_id
JOIN eval_task t ON t.id = r.task_id
JOIN teaching g ON g.id = t.teaching_id
WHERE g.course_name = '中国特色社会主义';

DELETE r FROM eval_record r
JOIN eval_task t ON t.id = r.task_id
JOIN teaching g ON g.id = t.teaching_id
WHERE g.course_name = '中国特色社会主义';

-- 删任务、删任课关系
DELETE t FROM eval_task t
JOIN teaching g ON g.id = t.teaching_id
WHERE g.course_name = '中国特色社会主义';

DELETE FROM teaching WHERE course_name = '中国特色社会主义';