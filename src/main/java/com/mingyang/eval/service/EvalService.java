package com.mingyang.eval.service;

import com.mingyang.eval.common.BizException;
import com.mingyang.eval.dto.SubmitReq;
import com.mingyang.eval.entity.EvalAnswer;
import com.mingyang.eval.entity.EvalRecord;
import com.mingyang.eval.entity.EvalScore;
import com.mingyang.eval.entity.EvalSubmitLog;
import com.mingyang.eval.entity.EvalTask;
import com.mingyang.eval.mapper.EvalAnswerMapper;
import com.mingyang.eval.mapper.EvalRecordMapper;
import com.mingyang.eval.mapper.EvalScoreMapper;
import com.mingyang.eval.mapper.EvalSubmitLogMapper;
import com.mingyang.eval.mapper.EvalTaskMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EvalService {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private EvalTaskMapper taskMapper;
    @Autowired
    private EvalSubmitLogMapper submitLogMapper;
    @Autowired
    private EvalRecordMapper recordMapper;
    @Autowired
    private EvalScoreMapper scoreMapper;
    @Autowired
    private EvalAnswerMapper answerMapper;

    /** 学生端：本班进行中的评价任务（只能看到自己班的任课教师） */
    public List<Map<String, Object>> studentTasks(Long studentId, Long classId) {
        String sql = """
                SELECT t.id AS taskId, u.real_name AS teacherName, g.course_name AS courseName,
                       t.end_time AS endTime, t.status AS status,
                       (SELECT COUNT(*) FROM eval_submit_log s
                         WHERE s.task_id = t.id AND s.student_id = ?) AS submitted
                FROM eval_task t
                JOIN teaching g ON g.id = t.teaching_id
                JOIN sys_user u ON u.id = t.teacher_id
                WHERE t.class_id = ? AND t.status = 1
                ORDER BY g.id
                """;
        return jdbc.queryForList(sql, studentId, classId);
    }

    /** 学生端：任务详情 + 题目（校验只能评本班教师） */
    public Map<String, Object> taskDetail(Long taskId, Long studentId, Long classId) {
        String sql = """
                SELECT t.id AS taskId, t.term_id AS termId, t.class_id AS classId, t.teacher_id AS teacherId,
                       g.course_name AS courseName, u.real_name AS teacherName, c.name AS className,
                       t.start_time AS startTime, t.end_time AS endTime, t.status AS status, t.anonymous AS anonymous
                FROM eval_task t
                JOIN teaching g ON g.id = t.teaching_id
                JOIN sys_user u ON u.id = t.teacher_id
                JOIN sys_class c ON c.id = t.class_id
                WHERE t.id = ?
                """;
        List<Map<String, Object>> rows = jdbc.queryForList(sql, taskId);
        if (rows.isEmpty()) throw new BizException("任务不存在");
        Map<String, Object> task = new HashMap<>(rows.get(0));

        Long taskClassId = ((Number) task.get("classId")).longValue();
        if (classId == null || !taskClassId.equals(classId)) throw new BizException("只能评价本班的任课教师");

        Long termId = ((Number) task.get("termId")).longValue();
        task.put("indicators", jdbc.queryForList("""
                SELECT id, category, question_no AS questionNo, name
                FROM eval_indicator
                WHERE term_id = ? AND status = 1
                ORDER BY sort, question_no
                """, termId));

        Integer submitted = jdbc.queryForObject(
                "SELECT COUNT(*) FROM eval_submit_log WHERE task_id = ? AND student_id = ?",
                Integer.class, taskId, studentId);
        task.put("submitted", submitted != null && submitted > 0);
        return task;
    }

    /** 学生端：提交评价 */
    @Transactional
    public void submit(Long studentId, SubmitReq req) {
        if (req.getTaskId() == null) throw new BizException("参数错误");
        EvalTask task = taskMapper.selectById(req.getTaskId());
        if (task == null) throw new BizException("任务不存在");
        if (task.getStatus() != 1) throw new BizException("该评价任务已结束");

        Map<String, Object> stu = jdbc.queryForMap(
                "SELECT class_id AS classId FROM sys_user WHERE id = ?", studentId);
        Object cid = stu.get("classId");
        if (cid == null || ((Number) cid).longValue() != task.getClassId())
            throw new BizException("只能评价本班的任课教师");

        if (LocalDateTime.now().isAfter(task.getEndTime())) throw new BizException("评价已截止");

        if (req.getScores() == null || req.getScores().isEmpty()) throw new BizException("请完成全部题目");
        for (SubmitReq.Item it : req.getScores()) {
            if (it.getScore() == null || it.getScore() < 1 || it.getScore() > 5)
                throw new BizException("评分必须在 1 到 5 之间");
        }

        // 判重：唯一索引 (task_id, student_id)
        EvalSubmitLog log = new EvalSubmitLog();
        log.setTaskId(task.getId());
        log.setStudentId(studentId);
        log.setSubmitTime(LocalDateTime.now());
        try {
            submitLogMapper.insert(log);
        } catch (DuplicateKeyException e) {
            throw new BizException("你已经提交过本次评价，不能重复提交");
        }

        double sum = 0;
        for (SubmitReq.Item it : req.getScores()) sum += it.getScore();
        BigDecimal avg = BigDecimal.valueOf(sum / req.getScores().size());
        BigDecimal total = avg.divide(BigDecimal.valueOf(5), 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100))
                .setScale(1, RoundingMode.HALF_UP);

        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0);
        EvalRecord record = new EvalRecord();
        record.setTaskId(task.getId());
        record.setStudentId(studentId);
        record.setBatchNo(task.getId() + "-" + now.format(DateTimeFormatter.ofPattern("yyyyMMddHHmm")));
        record.setTotalScore(total);
        record.setOverall(req.getOverall() == null ? 0 : req.getOverall());
        record.setTagsGood(trim(req.getTagsGood(), 200));
        record.setTagsImprove(trim(req.getTagsImprove(), 200));
        record.setSubmitTime(now);
        record.setStatus(1);
        recordMapper.insert(record);

        List<EvalScore> scores = new ArrayList<>();
        for (SubmitReq.Item it : req.getScores()) {
            EvalScore s = new EvalScore();
            s.setRecordId(record.getId());
            s.setIndicatorId(it.getIndicatorId());
            s.setScore(BigDecimal.valueOf(it.getScore()));
            scores.add(s);
        }
        for (EvalScore s : scores) scoreMapper.insert(s);

        if (req.getAnswers() != null) {
            req.getAnswers().forEach((k, v) -> {
                if (v == null || v.isBlank()) return;
                EvalAnswer a = new EvalAnswer();
                a.setRecordId(record.getId());
                a.setQuestionNo(Integer.parseInt(k.replace("q", "")));
                a.setAnswerText(trim(v, 1000));
                answerMapper.insert(a);
            });
        }
    }

    /** 教师端：本人被评任务汇总 */
    public List<Map<String, Object>> teacherTasks(Long teacherId) {
        return jdbc.queryForList("""
                SELECT t.id AS taskId, c.name AS className, g.course_name AS courseName,
                       IFNULL(s.valid_count, 0) AS validCount, s.avg_score AS avgScore,
                       s.avg_overall AS avgOverall, t.status AS status,
                       (SELECT COUNT(*) FROM sys_user u WHERE u.class_id = t.class_id AND u.role = 1) AS studentCount
                FROM eval_task t
                JOIN teaching g ON g.id = t.teaching_id
                JOIN sys_class c ON c.id = t.class_id
                LEFT JOIN v_task_stat s ON s.task_id = t.id
                WHERE t.teacher_id = ?
                ORDER BY c.name, g.course_name
                """, teacherId);
    }

    /** 教师端：单任务各题均分 */
    public List<Map<String, Object>> taskIndicators(Long taskId) {
        return jdbc.queryForList("""
                SELECT i.question_no AS questionNo, i.category AS category, i.name AS name,
                       s.avg_score AS avgScore
                FROM eval_indicator i
                LEFT JOIN (SELECT * FROM v_indicator_stat WHERE task_id = ?) s ON s.indicator_id = i.id
                WHERE i.term_id = (SELECT term_id FROM eval_task WHERE id = ?)
                  AND i.status = 1
                ORDER BY i.sort, i.question_no
                """, taskId, taskId);
    }

    /** 教务端：总览（按班级分类） */
    public Map<String, Object> overview() {
        Map<String, Object> m = new HashMap<>();
        m.put("classes", jdbc.queryForList("""
                SELECT c.id AS classId, c.name AS className, c.grade AS grade,
                       (SELECT COUNT(*) FROM sys_user u WHERE u.class_id = c.id AND u.role = 1) AS studentCount,
                       (SELECT COUNT(*) FROM eval_task t WHERE t.class_id = c.id AND t.status = 1) AS teacherCount,
                       (SELECT COUNT(*) FROM eval_submit_log s JOIN eval_task t2 ON t2.id = s.task_id
                         WHERE t2.class_id = c.id AND t2.status = 1) AS submitCount
                FROM sys_class c ORDER BY c.id
                """));
        m.put("stat", jdbc.queryForMap("""
                SELECT (SELECT COUNT(*) FROM sys_user WHERE role = 1) AS studentTotal,
                       (SELECT COUNT(*) FROM sys_user WHERE role = 2) AS teacherTotal,
                       (SELECT COUNT(*) FROM eval_task WHERE status = 1) AS taskTotal,
                       (SELECT COUNT(*) FROM eval_record WHERE status = 1) AS recordTotal,
                       (SELECT ROUND(AVG(total_score),1) FROM eval_record WHERE status = 1) AS avgScore
                """));

        // 每个班已完成全部评价的学生数
        List<Map<String, Object>> classes = (List<Map<String, Object>>) m.get("classes");
        for (Map<String, Object> c : classes) {
            Long cid = ((Number) c.get("classId")).longValue();
            int teacherCount = ((Number) c.get("teacherCount")).intValue();
            int done = countDoneStudents(cid, teacherCount);
            c.put("doneStudents", done);
            c.put("pendingStudents", ((Number) c.get("studentCount")).intValue() - done);
        }
        return m;
    }

    /** 教务端：单个班级详情（教师进度 + 未评学生名单） */
    public Map<String, Object> classDetail(Long classId) {
        List<Map<String, Object>> cls = jdbc.queryForList(
                "SELECT id AS classId, name AS className, grade FROM sys_class WHERE id = ?", classId);
        if (cls.isEmpty()) throw new BizException("班级不存在");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("classInfo", cls.get(0));

        List<Map<String, Object>> teachers = jdbc.queryForList("""
                SELECT t.id AS taskId, u.real_name AS teacherName, g.course_name AS courseName,
                       (SELECT COUNT(*) FROM sys_user su WHERE su.class_id = t.class_id AND su.role = 1) AS studentCount,
                       (SELECT COUNT(*) FROM eval_submit_log s WHERE s.task_id = t.id) AS submitted,
                       vs.avg_score AS avgScore, vs.avg_overall AS avgOverall
                FROM eval_task t
                JOIN teaching g ON g.id = t.teaching_id
                JOIN sys_user u ON u.id = t.teacher_id
                LEFT JOIN v_task_stat vs ON vs.task_id = t.id
                WHERE t.class_id = ? AND t.status = 1
                ORDER BY u.real_name, g.course_name
                """, classId);
        int teacherCount = teachers.size();
        for (Map<String, Object> t : teachers) {
            int need = ((Number) t.get("studentCount")).intValue();
            int got = ((Number) t.get("submitted")).intValue();
            t.put("rate", need == 0 ? 0 : Math.round(got * 100.0 / need));
        }
        m.put("teachers", teachers);

        // 学生完成情况
        List<Map<String, Object>> students = jdbc.queryForList("""
                SELECT u.id AS studentId, u.username AS no, u.real_name AS name,
                       (SELECT COUNT(*) FROM eval_submit_log s JOIN eval_task t ON t.id = s.task_id
                         WHERE s.student_id = u.id AND t.class_id = ? AND t.status = 1) AS done
                FROM sys_user u
                WHERE u.class_id = ? AND u.role = 1
                ORDER BY u.username
                """, classId, classId);

        // 缺评明细：t.task_id x 学生 -> 未提交记录
        List<Map<String, Object>> pairs = jdbc.queryForList("""
                SELECT t.id AS taskId, u2.real_name AS teacherName, g.course_name AS courseName
                FROM eval_task t
                JOIN teaching g ON g.id = t.teaching_id
                JOIN sys_user u2 ON u2.id = t.teacher_id
                WHERE t.class_id = ? AND t.status = 1
                ORDER BY u2.real_name
                """, classId);
        Map<Long, String> taskLabel = new LinkedHashMap<>();
        for (Map<String, Object> p : pairs) {
            taskLabel.put(((Number) p.get("taskId")).longValue(),
                    p.get("courseName") + "·" + p.get("teacherName"));
        }
        List<Map<String, Object>> submittedPairs = jdbc.queryForList("""
                SELECT s.student_id AS studentId, s.task_id AS taskId
                FROM eval_submit_log s JOIN eval_task t ON t.id = s.task_id
                WHERE t.class_id = ? AND t.status = 1
                """, classId);
        Map<Long, List<Long>> doneMap = new HashMap<>();
        for (Map<String, Object> sp : submittedPairs) {
            doneMap.computeIfAbsent(((Number) sp.get("studentId")).longValue(), k -> new ArrayList<>())
                    .add(((Number) sp.get("taskId")).longValue());
        }

        List<Map<String, Object>> pending = new ArrayList<>();
        List<Map<String, Object>> finished = new ArrayList<>();
        for (Map<String, Object> s : students) {
            Long sid = ((Number) s.get("studentId")).longValue();
            List<Long> doneTasks = doneMap.getOrDefault(sid, new ArrayList<>());
            List<String> missing = new ArrayList<>();
            for (Map.Entry<Long, String> e : taskLabel.entrySet()) {
                if (!doneTasks.contains(e.getKey())) missing.add(e.getValue());
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("studentId", sid);
            row.put("no", s.get("no"));
            row.put("name", s.get("name"));
            row.put("done", doneTasks.size());
            row.put("total", teacherCount);
            row.put("missing", missing);
            if (missing.isEmpty()) finished.add(row);
            else pending.add(row);
        }
        m.put("studentCount", students.size());
        m.put("teacherCount", teacherCount);
        m.put("doneStudents", finished.size());
        m.put("pendingStudents", pending.size());
        m.put("pending", pending);
        m.put("finished", finished);
        return m;
    }

    private int countDoneStudents(Long classId, int teacherCount) {
        if (teacherCount == 0) return 0;
        Integer n = jdbc.queryForObject("""
                SELECT COUNT(*) FROM (
                  SELECT s.student_id FROM eval_submit_log s
                  JOIN eval_task t ON t.id = s.task_id
                  WHERE t.class_id = ? AND t.status = 1
                  GROUP BY s.student_id HAVING COUNT(DISTINCT s.task_id) >= ?
                ) x
                """, Integer.class, classId, teacherCount);
        return n == null ? 0 : n;
    }

    /** 教务端：全体任课教师的被评统计（跨班教师合并成一行） */
    public List<Map<String, Object>> teacherStats() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT u.id AS teacherId, u.username AS teacherNo, u.real_name AS teacherName,
                       (SELECT GROUP_CONCAT(DISTINCT g2.course_name ORDER BY g2.course_name SEPARATOR '、')
                          FROM eval_task t2 JOIN teaching g2 ON g2.id = t2.teaching_id
                         WHERE t2.teacher_id = u.id AND t2.status = 1) AS courses,
                       (SELECT COUNT(DISTINCT t3.class_id) FROM eval_task t3
                         WHERE t3.teacher_id = u.id AND t3.status = 1) AS classCount,
                       (SELECT COUNT(*) FROM eval_task t4
                         WHERE t4.teacher_id = u.id AND t4.status = 1) AS taskCount,
                       (SELECT COUNT(*) FROM eval_task t5 JOIN sys_user su ON su.class_id = t5.class_id AND su.role = 1
                         WHERE t5.teacher_id = u.id AND t5.status = 1) AS needCount,
                       (SELECT COUNT(*) FROM eval_submit_log s JOIN eval_task t6 ON t6.id = s.task_id
                         WHERE t6.teacher_id = u.id AND t6.status = 1) AS submitted,
                       (SELECT ROUND(AVG(r.total_score), 1) FROM eval_record r
                          JOIN eval_task t7 ON t7.id = r.task_id
                         WHERE t7.teacher_id = u.id AND t7.status = 1 AND r.status = 1) AS avgScore,
                       (SELECT ROUND(AVG(r.overall), 2) FROM eval_record r
                          JOIN eval_task t8 ON t8.id = r.task_id
                         WHERE t8.teacher_id = u.id AND t8.status = 1 AND r.status = 1 AND r.overall > 0) AS avgOverall,
                       (SELECT COUNT(DISTINCT s9.student_id) FROM eval_submit_log s9
                          JOIN eval_task t9 ON t9.id = s9.task_id
                         WHERE t9.teacher_id = u.id AND t9.status = 1) AS studentCount
                FROM sys_user u
                WHERE u.role = 2
                ORDER BY u.real_name
                """);
        for (Map<String, Object> r : rows) {
            int need = r.get("needCount") == null ? 0 : ((Number) r.get("needCount")).intValue();
            int got = r.get("submitted") == null ? 0 : ((Number) r.get("submitted")).intValue();
            r.put("rate", need == 0 ? 0 : Math.round(got * 100.0 / need));
        }
        return rows;
    }

    /** 教务端：单个教师的被评明细（按班级拆分 + 逐条学生评价） */
    public Map<String, Object> teacherDetail(Long teacherId) {
        List<Map<String, Object>> info = jdbc.queryForList("""
                SELECT u.id AS teacherId, u.username AS teacherNo, u.real_name AS teacherName
                FROM sys_user u WHERE u.id = ? AND u.role = 2
                """, teacherId);
        if (info.isEmpty()) throw new BizException("教师不存在");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("teacher", info.get(0));

        // 按班级 + 课程拆分
        List<Map<String, Object>> tasks = jdbc.queryForList("""
                SELECT t.id AS taskId, c.id AS classId, c.name AS className, g.course_name AS courseName,
                       (SELECT COUNT(*) FROM sys_user su WHERE su.class_id = c.id AND su.role = 1) AS needCount,
                       (SELECT COUNT(*) FROM eval_submit_log s WHERE s.task_id = t.id) AS submitted,
                       (SELECT ROUND(AVG(r.total_score), 1) FROM eval_record r
                         WHERE r.task_id = t.id AND r.status = 1) AS avgScore,
                       (SELECT ROUND(AVG(r.overall), 2) FROM eval_record r
                         WHERE r.task_id = t.id AND r.status = 1 AND r.overall > 0) AS avgOverall
                FROM eval_task t
                JOIN sys_class c ON c.id = t.class_id
                JOIN teaching g ON g.id = t.teaching_id
                WHERE t.teacher_id = ? AND t.status = 1
                ORDER BY c.id, g.course_name
                """, teacherId);
        for (Map<String, Object> t : tasks) {
            int need = ((Number) t.get("needCount")).intValue();
            int got = ((Number) t.get("submitted")).intValue();
            t.put("rate", need == 0 ? 0 : Math.round(got * 100.0 / need));
        }
        m.put("tasks", tasks);

        // 汇总
        Map<String, Object> sum = jdbc.queryForMap("""
                SELECT COUNT(*) AS submitted, COUNT(DISTINCT s.student_id) AS studentCount,
                       (SELECT ROUND(AVG(r.total_score), 1) FROM eval_record r JOIN eval_task t ON t.id = r.task_id
                         WHERE t.teacher_id = ? AND t.status = 1 AND r.status = 1) AS avgScore,
                       (SELECT ROUND(AVG(r.overall), 2) FROM eval_record r JOIN eval_task t ON t.id = r.task_id
                         WHERE t.teacher_id = ? AND t.status = 1 AND r.status = 1 AND r.overall > 0) AS avgOverall
                FROM eval_submit_log s JOIN eval_task t2 ON t2.id = s.task_id
                WHERE t2.teacher_id = ? AND t2.status = 1
                """, teacherId, teacherId, teacherId);
        long needTotal = 0;
        for (Map<String, Object> t : tasks) needTotal += ((Number) t.get("needCount")).longValue();
        sum.put("needCount", needTotal);
        sum.put("taskCount", tasks.size());
        sum.put("classCount", tasks.stream().map(t -> t.get("classId")).distinct().count());
        sum.put("rate", needTotal == 0 ? 0 : Math.round(((Number) sum.get("submitted")).longValue() * 100.0 / needTotal));
        m.put("summary", sum);

        // 逐条学生评价（教务可见身份；教师端走 teacherFeedback，不含身份）
        List<Map<String, Object>> recs = jdbc.queryForList("""
                SELECT u.username AS no, u.real_name AS name, c.name AS className, g.course_name AS courseName,
                       s.submit_time AS submitTime, r.total_score AS totalScore, r.overall AS overall,
                       r.tags_good AS tagsGood, r.tags_improve AS tagsImprove,
                       r.id AS recordId
                FROM eval_submit_log s
                JOIN eval_task t ON t.id = s.task_id
                JOIN sys_user u ON u.id = s.student_id
                JOIN sys_class c ON c.id = u.class_id
                JOIN teaching g ON g.id = t.teaching_id
                LEFT JOIN eval_record r ON r.task_id = s.task_id AND r.student_id = s.student_id AND r.status = 1
                WHERE t.teacher_id = ? AND t.status = 1
                ORDER BY c.id, u.username
                """, teacherId);
        attachAnswers(recs);
        m.put("records", recs);
        return m;
    }

    /** 教师端：本人某任务收到的文字评价（匿名，不含学号姓名） */
    public List<Map<String, Object>> teacherFeedback(Long taskId, Long teacherId) {
        List<Map<String, Object>> list = jdbc.queryForList("""
                SELECT r.id AS recordId, s.submit_time AS submitTime, r.overall AS overall,
                       r.tags_good AS tagsGood, r.tags_improve AS tagsImprove
                FROM eval_record r
                JOIN eval_task t ON t.id = r.task_id AND t.status = 1 AND t.teacher_id = ?
                LEFT JOIN eval_submit_log s ON s.task_id = r.task_id AND s.student_id = r.student_id
                WHERE r.task_id = ? AND r.status = 1
                ORDER BY r.id
                """, teacherId, taskId);
        attachAnswers(list);
        return list;
    }

    /** 给每份评价挂上开放题原文：answers = {"101": "…", "102": "…"} */
    private void attachAnswers(List<Map<String, Object>> recs) {
        if (recs == null || recs.isEmpty()) return;
        List<Long> ids = new ArrayList<>();
        for (Map<String, Object> r : recs) {
            Object rid = r.get("recordId");
            if (rid instanceof Number n) ids.add(n.longValue());
        }
        Map<Long, Map<String, String>> byRec = new HashMap<>();
        if (!ids.isEmpty()) {
            for (Map<String, Object> row : jdbc.queryForList(
                    "SELECT record_id AS recordId, question_no AS qno, answer_text AS txt FROM eval_answer "
                            + "WHERE record_id IN (" + String.join(",", ids.stream().map(String::valueOf).toList())
                            + ") ORDER BY question_no")) {
                Long rid = ((Number) row.get("recordId")).longValue();
                byRec.computeIfAbsent(rid, k -> new LinkedHashMap<>())
                        .put(String.valueOf(row.get("qno")), (String) row.get("txt"));
            }
        }
        for (Map<String, Object> r : recs) {
            Object rid = r.get("recordId");
            Map<String, String> ans = rid instanceof Number n ? byRec.get(n.longValue()) : null;
            r.put("answers", ans == null ? new LinkedHashMap<String, String>() : ans);
        }
    }

    private String trim(String s, int max) {
        if (s == null) return null;
        s = s.trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}