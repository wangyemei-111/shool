package com.mingyang.eval.controller;

import com.mingyang.eval.common.R;
import com.mingyang.eval.dto.SubmitReq;
import com.mingyang.eval.service.EvalService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/student")
public class StudentController {

    @Autowired
    private EvalService evalService;

    @GetMapping("/tasks")
    public R<List<Map<String, Object>>> tasks(HttpServletRequest req) {
        Long uid = (Long) req.getAttribute("uid");
        Long classId = (Long) req.getAttribute("classId");
        if (classId == null) return R.fail(400, "当前账号未绑定班级");
        return R.ok(evalService.studentTasks(uid, classId));
    }

    @GetMapping("/task/{id}")
    public R<Map<String, Object>> task(@PathVariable("id") Long id, HttpServletRequest req) {
        Long uid = (Long) req.getAttribute("uid");
        Long classId = (Long) req.getAttribute("classId");
        return R.ok(evalService.taskDetail(id, uid, classId));
    }

    @PostMapping("/submit")
    public R<Void> submit(@RequestBody SubmitReq body, HttpServletRequest req) {
        Long uid = (Long) req.getAttribute("uid");
        evalService.submit(uid, body);
        return R.ok();
    }
}