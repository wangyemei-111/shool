package com.mingyang.eval.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.mingyang.eval.common.BizException;
import com.mingyang.eval.common.JwtUtil;
import com.mingyang.eval.common.R;
import com.mingyang.eval.entity.SysUser;
import com.mingyang.eval.mapper.SysUserMapper;
import com.mingyang.eval.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AuthController {

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private SessionService sessionService;

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @GetMapping("/ping")
    public R<String> ping() {
        return R.ok("pong");
    }

    /**
     * 登录。role 由登录页固定传入：1 学生 / 2 教师 / 3 教务，账号角色不符直接拒绝，
     * 避免学生账号从教师页或教务页登进去。
     */
    @PostMapping("/auth/login")
    public R<Map<String, Object>> login(@RequestBody Map<String, Object> body) {
        String username = body.get("username") == null ? null : String.valueOf(body.get("username"));
        String password = body.get("password") == null ? null : String.valueOf(body.get("password"));
        Integer role = body.get("role") == null ? null : Integer.valueOf(String.valueOf(body.get("role")));
        if (username == null || password == null) throw new BizException("请输入账号和密码");
        if (role == null || role < 1 || role > 3) throw new BizException("请选择登录身份");

        SysUser u = userMapper.selectOne(new QueryWrapper<SysUser>().eq("username", username.trim()));
        if (u == null) throw new BizException("账号不存在");
        if (u.getStatus() == null || u.getStatus() != 1) throw new BizException("账号已停用");
        if (!role.equals(u.getRole())) {
            throw new BizException(role == 1 ? "该账号不是学生账号，请返回选择正确身份登录"
                    : role == 2 ? "该账号不是教师账号，请返回选择正确身份登录"
                    : "该账号不是教务账号，请返回选择正确身份登录");
        }
        if (!encoder.matches(password, u.getPassword())) throw new BizException("密码错误");

        // 单设备登录：签发新会话，旧设备 token 立即失效
        String sid = sessionService.issue(u.getId());

        Map<String, Object> m = new HashMap<>();
        m.put("token", JwtUtil.create(u.getId(), u.getUsername(), u.getRole(), u.getClassId(), sid));
        m.put("role", u.getRole());
        m.put("name", u.getRealName());
        m.put("username", u.getUsername());
        m.put("classId", u.getClassId());
        return R.ok(m);
    }

    @PostMapping("/auth/logout")
    public R<Void> logout(HttpServletRequest req) {
        Long uid = (Long) req.getAttribute("uid");
        if (uid != null) sessionService.clear(uid);
        return R.ok();
    }
}