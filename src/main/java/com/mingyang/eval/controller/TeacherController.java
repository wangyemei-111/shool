package com.mingyang.eval.controller;

import com.mingyang.eval.common.R;
import com.mingyang.eval.service.EvalService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teacher")
public class TeacherController {

    @Autowired
    private EvalService evalService;

    @GetMapping("/tasks")
    public R<List<Map<String, Object>>> tasks(HttpServletRequest req) {
        Long uid = (Long) req.getAttribute("uid");
        return R.ok(evalService.teacherTasks(uid));
    }

    @GetMapping("/task/{id}/indicators")
    public R<List<Map<String, Object>>> indicators(@PathVariable("id") Long id) {
        return R.ok(evalService.taskIndicators(id));
    }

    /** 匿名文字评价：总体满意度 + 多选标签 + 4 道开放题原文，不含学生身份 */
    @GetMapping("/task/{id}/feedback")
    public R<List<Map<String, Object>>> feedback(@PathVariable("id") Long id, HttpServletRequest req) {
        Long uid = (Long) req.getAttribute("uid");
        return R.ok(evalService.teacherFeedback(id, uid));
    }
}