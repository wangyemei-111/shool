package com.mingyang.eval.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 首次启动按 resources/data/roster.json 灌入真实数据：
 * 4 个班（93 名学生）、14 位教师、46 条任课关系、46 个评价任务、20 道问卷指标。
 * 同时按比例生成一部分已提交记录，方便教务端看到参评进度和未评名单。
 */
@Component
public class DataLoader implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataLoader.class);

    @Autowired
    private JdbcTemplate jdbc;

    private final ObjectMapper om = new ObjectMapper();
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final Random random = new Random(20261205);

    private static final String[] QUESTIONS = {
            "教师按时上下课，不无故缺课、调课或迟到早退。",
            "教师备课充分，讲授内容条理清晰，课堂节奏安排合理。",
            "教师熟悉课程内容，讲解准确，重点、难点突出。",
            "教学内容与专业培养目标、岗位需求联系紧密。",
            "教师能结合中职学生特点安排教学，内容难度适中。",
            "教师教学方法多样，能激发学习兴趣，课堂气氛较好。",
            "教师注重实践操作和技能训练，示范、指导到位。",
            "课堂组织有序，教师能维持良好课堂纪律。",
            "教师尊重学生，耐心答疑，不歧视、不讽刺学生。",
            "教师着装得体，言行规范，为人师表。",
            "教师布置作业适量，批改及时，反馈明确。",
            "教师能利用课余时间或线上方式提供辅导。",
            "教师公平对待每位学生，评价方式合理。",
            "教师关注学生听课状态，能及时调整教学节奏。",
            "教师使用教材、课件、实训设备等教学资源恰当。",
            "通过本课程学习，我掌握了基本知识和技能。",
            "本课程对我今后实习、就业或升学有帮助。",
            "教师能听取学生意见，改进教学。",
            "教师在教学过程中重视安全教育和职业规范教育。",
            "总体而言，我对该教师本学期教学满意。"
    };

    private static final String[] CATEGORIES = {
            "教学规范", "教学内容", "教学内容", "教学内容", "教学内容",
            "教学组织", "教学组织", "课堂管理", "师德师风", "师德师风",
            "作业辅导", "作业辅导", "师德师风", "课堂管理", "教学组织",
            "教学效果", "教学效果", "师德师风", "教学效果", "教学效果"
    };

    @Override
    public void run(String... args) {
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user", Integer.class);
        if (count != null && count > 0) {
            log.info("数据库已有用户数据，跳过初始化");
            return;
        }

        long start = System.currentTimeMillis();
        try (InputStream in = new ClassPathResource("data/roster.json").getInputStream()) {
            JsonNode root = om.readTree(in);
            load(root);
        } catch (Exception e) {
            throw new IllegalStateException("花名册数据加载失败", e);
        }
        log.info("数据初始化完成，用时 {} ms", System.currentTimeMillis() - start);
    }

    private void load(JsonNode root) {
        String pwd = encoder.encode("123456");

        // 评教周期
        JsonNode term = root.get("term");
        jdbc.update("INSERT INTO eval_term(name, start_date, end_date, status) VALUES (?,?,?,1)",
                term.get("name").asText(), term.get("start").asText(), term.get("end").asText());
        Long termId = jdbc.queryForObject("SELECT id FROM eval_term WHERE name = ?", Long.class,
                term.get("name").asText());

        // 管理员
        jdbc.update("INSERT INTO sys_user(username, password, real_name, role, class_id, status) VALUES (?,?,?,3,NULL,1)",
                "admin", encoder.encode("MYzzjwc111"), "教务管理员");
        Long adminId = jdbc.queryForObject("SELECT id FROM sys_user WHERE username = 'admin'", Long.class);

        // 问卷指标
        for (int i = 0; i < QUESTIONS.length; i++) {
            jdbc.update("INSERT INTO eval_indicator(term_id, category, question_no, name, weight, max_score, sort, status) " +
                            "VALUES (?,?,?,?,?,5.0,?,1)",
                    termId, CATEGORIES[i], i + 1, QUESTIONS[i], 5, i + 1);
        }
        List<Long> indicatorIds = jdbc.queryForList(
                "SELECT id FROM eval_indicator WHERE term_id = ? ORDER BY sort", Long.class, termId);

        // 教师
        Map<String, Long> teacherIdByName = new LinkedHashMap<>();
        for (JsonNode t : root.get("teachers")) {
            String no = t.get("no").asText();
            String name = t.get("name").asText();
            jdbc.update("INSERT INTO sys_user(username, password, real_name, role, class_id, status) VALUES (?,?,?,2,NULL,1)",
                    no, pwd, name);
            teacherIdByName.put(name, jdbc.queryForObject("SELECT id FROM sys_user WHERE username = ?", Long.class, no));
        }

        List<Long> taskIds = new ArrayList<>();
        Map<Long, List<Long>> classStudents = new HashMap<>();
        Map<Long, Integer> classTaskCount = new HashMap<>();

        for (JsonNode c : root.get("classes")) {
            String className = c.get("name").asText();
            jdbc.update("INSERT INTO sys_class(grade, name, head_teacher_id, status) VALUES (?,?,NULL,1)",
                    c.get("grade").asText(), className);
            Long classId = jdbc.queryForObject("SELECT id FROM sys_class WHERE name = ?", Long.class, className);

            List<Long> sids = new ArrayList<>();
            for (JsonNode s : c.get("students")) {
                String no = s.get("no").asText();
                // 学生初始密码：my + 学号
                jdbc.update("INSERT INTO sys_user(username, password, real_name, role, class_id, status) VALUES (?,?,?,1,?,1)",
                        no, encoder.encode("my" + no), s.get("name").asText(), classId);
                sids.add(jdbc.queryForObject("SELECT id FROM sys_user WHERE username = ?", Long.class, no));
            }
            classStudents.put(classId, sids);

            int cnt = 0;
            for (JsonNode co : c.get("courses")) {
                String course = co.get("course").asText();
                Long teacherId = teacherIdByName.get(co.get("teacher").asText());
                jdbc.update("INSERT INTO teaching(term_id, class_id, teacher_id, course_name, status) VALUES (?,?,?,?,1)",
                        termId, classId, teacherId, course);
                Long teachingId = jdbc.queryForObject(
                        "SELECT id FROM teaching WHERE term_id=? AND class_id=? AND teacher_id=? AND course_name=?",
                        Long.class, termId, classId, teacherId, course);

                jdbc.update("INSERT INTO eval_task(term_id, teaching_id, class_id, teacher_id, start_time, end_time, anonymous, status, created_by) " +
                                "VALUES (?,?,?,?,?,?,1,1,?)",
                        termId, teachingId, classId, teacherId,
                        LocalDateTime.of(2026, 12, 1, 0, 0), LocalDateTime.of(2027, 1, 20, 23, 59), adminId);
                taskIds.add(jdbc.queryForObject("SELECT id FROM eval_task WHERE teaching_id = ?", Long.class, teachingId));
                cnt++;
            }
            classTaskCount.put(classId, cnt);
        }

        // 演示数据默认不生成，需要时启动加 -Deval.seedDemo=true
        int records = Boolean.getBoolean("eval.seedDemo")
                ? seedSubmissions(classStudents, classTaskCount, indicatorIds) : 0;

        Integer students = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE role = 1", Integer.class);
        log.info("已灌入：{} 个班 / {} 名学生 / {} 位教师 / {} 个评价任务 / {} 条评价记录",
                classStudents.size(), students, teacherIdByName.size(), taskIds.size(), records);
        log.info("学生账号 26001~26093（密码 my+学号），教师账号 T01~T14（密码 123456），管理员 admin（密码 MYzzjwc111）");
    }

    /** 按学生生成参评记录：约 30% 全部评完、40% 评了一部分、30% 基本没评 */
    private int seedSubmissions(Map<Long, List<Long>> classStudents,
                                Map<Long, Integer> classTaskCount,
                                List<Long> indicatorIds) {
        int total = 0;
        for (Map.Entry<Long, List<Long>> e : classStudents.entrySet()) {
            Long classId = e.getKey();
            int taskCount = classTaskCount.get(classId);
            List<Long> tasks = jdbc.queryForList(
                    "SELECT id FROM eval_task WHERE class_id = ? AND status = 1 ORDER BY id", Long.class, classId);

            for (Long sid : e.getValue()) {
                double roll = random.nextDouble();
                int k;
                if (roll < 0.30) k = taskCount;                       // 全部评完
                else if (roll < 0.70) k = (int) Math.round(taskCount * (0.4 + random.nextDouble() * 0.4)); // 部分
                else k = (int) Math.round(taskCount * random.nextDouble() * 0.3); // 基本没评

                List<Long> pool = new ArrayList<>(tasks);
                java.util.Collections.shuffle(pool, random);
                for (int i = 0; i < Math.min(k, pool.size()); i++) {
                    total += submitOne(pool.get(i), sid, indicatorIds);
                }
            }
        }
        return total;
    }

    private int submitOne(Long taskId, Long studentId, List<Long> indicatorIds) {
        LocalDateTime now = LocalDateTime.now().withSecond(0).withNano(0)
                .minusMinutes(random.nextInt(60 * 24 * 6));

        jdbc.update("INSERT INTO eval_submit_log(task_id, student_id, submit_time) VALUES (?,?,?)", taskId, studentId, now);

        double sum = 0;
        List<Integer> scores = new ArrayList<>();
        for (int i = 0; i < indicatorIds.size(); i++) {
            int s = 3 + random.nextInt(3);
            scores.add(s);
            sum += s;
        }
        double avg = sum / scores.size();
        BigDecimal total = BigDecimal.valueOf(avg).divide(BigDecimal.valueOf(5), 4, RoundingMode.HALF_UP)
                .multiply(BigDecimal.valueOf(100)).setScale(1, RoundingMode.HALF_UP);
        int overall = avg >= 4.6 ? 5 : avg >= 3.8 ? 4 : 3;

        Long recordId = insertReturningId(
                "INSERT INTO eval_record(task_id, batch_no, total_score, overall, tags_good, tags_improve, submit_time, status) VALUES (?,?,?,?,?,?,?,1)",
                taskId, taskId + "-" + now.format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd")),
                total, overall,
                random.nextBoolean() ? "教学态度认真,实践指导到位" : "专业知识扎实,课堂管理有效",
                random.nextBoolean() ? "实践操作机会不足" : "教学进度过快或过慢",
                now);

        List<Object[]> rows = new ArrayList<>();
        for (int i = 0; i < indicatorIds.size(); i++) {
            rows.add(new Object[]{recordId, indicatorIds.get(i), scores.get(i)});
        }
        jdbc.batchUpdate("INSERT INTO eval_score(record_id, indicator_id, score) VALUES (?,?,?)", rows);
        return 1;
    }

    private Long insertReturningId(String sql, Object... args) {
        GeneratedKeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) ps.setObject(i + 1, args[i]);
            return ps;
        }, kh);
        Number key = kh.getKey();
        return key == null ? null : key.longValue();
    }
}