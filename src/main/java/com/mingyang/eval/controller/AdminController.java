package com.mingyang.eval.controller;

import com.mingyang.eval.common.R;
import com.mingyang.eval.service.EvalService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    @Autowired
    private EvalService evalService;

    @GetMapping("/overview")
    public R<Map<String, Object>> overview() {
        return R.ok(evalService.overview());
    }

    /** 单个班级：教师进度 + 未评学生名单 */
    @GetMapping("/class/{id}")
    public R<Map<String, Object>> classDetail(@PathVariable("id") Long id) {
        return R.ok(evalService.classDetail(id));
    }

    /** 全体教师被评统计（跨班任教合并为一行） */
    @GetMapping("/teachers")
    public R<List<Map<String, Object>>> teachers() {
        return R.ok(evalService.teacherStats());
    }

    /** 单个教师：按班级拆分的分数构成 + 逐条学生评价 */
    @GetMapping("/teacher/{id}")
    public R<Map<String, Object>> teacherDetail(@PathVariable("id") Long id) {
        return R.ok(evalService.teacherDetail(id));
    }
}