package com.mingyang.eval.config;

import com.mingyang.eval.common.JwtUtil;
import com.mingyang.eval.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Autowired
    private SessionService sessionService;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) return true;

        String auth = req.getHeader("Authorization");
        String token = auth != null && auth.startsWith("Bearer ") ? auth.substring(7) : null;
        String[] p = JwtUtil.parse(token);
        if (p == null) {
            return reject(resp, 401, "登录已失效，请重新登录");
        }

        Long uid = Long.parseLong(p[0]);
        int role = Integer.parseInt(p[2]);
        String sid = p[4];

        // 单设备登录校验：token 里的会话已不是该账号当前会话，说明在别处登录过
        int state = sessionService.check(uid, sid);
        if (state == 0) return reject(resp, 401, "登录已失效，请重新登录");
        if (state == 2) return reject(resp, 401, "你的账号已在其他设备登录");

        // 角色与接口路径匹配，防止学生 token 调教务接口
        String uri = req.getRequestURI();
        if (uri.startsWith("/api/admin") && role != 3) return reject(resp, 403, "无权访问教务功能");
        if (uri.startsWith("/api/teacher") && role != 2) return reject(resp, 403, "无权访问教师功能");
        if (uri.startsWith("/api/student") && role != 1) return reject(resp, 403, "无权访问学生功能");

        req.setAttribute("uid", uid);
        req.setAttribute("role", role);
        req.setAttribute("classId", p[3].isEmpty() ? null : Long.parseLong(p[3]));
        return true;
    }

    private boolean reject(HttpServletResponse resp, int code, String msg) throws Exception {
        resp.setStatus(code == 403 ? 403 : 401);
        resp.setContentType("application/json;charset=UTF-8");
        resp.getOutputStream().write(("{\"code\":" + code + ",\"msg\":\"" + msg + "\"}")
                .getBytes(StandardCharsets.UTF_8));
        return false;
    }
}