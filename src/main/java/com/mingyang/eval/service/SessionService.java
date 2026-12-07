package com.mingyang.eval.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 单设备登录：每个账号同一时刻只有一个有效会话。
 * 新登录会覆盖 sys_user.session_id，旧设备的 token 里 sid 对不上，下一次请求即被判定为“已在其他设备登录”。
 * 内存里缓存一份 userId -> sid，避免每个接口都查库（单实例部署适用）。
 */
@Service
public class SessionService {

    @Autowired
    private JdbcTemplate jdbc;

    private final Map<Long, String> cache = new ConcurrentHashMap<>();

    /** 登录成功调用：作废旧会话并返回新的 sid */
    public String issue(Long userId) {
        String sid = UUID.randomUUID().toString().replace("-", "");
        jdbc.update("UPDATE sys_user SET session_id = ?, session_time = NOW() WHERE id = ?", sid, userId);
        cache.put(userId, sid);
        return sid;
    }

    /** 校验 token 里的 sid 是否仍是当前有效会话
     *  返回 1=有效；0=无有效会话（已退出/账号未登录）；2=已被其他设备顶掉 */
    public int check(Long userId, String sid) {
        if (sid == null || sid.isEmpty()) return 0;
        String current = cache.get(userId);
        if (current == null) {
            List<String> rows = jdbc.queryForList(
                    "SELECT session_id FROM sys_user WHERE id = ?", String.class, userId);
            current = rows.isEmpty() ? null : rows.get(0);
            if (current == null) return 0;
            cache.put(userId, current);
        }
        return sid.equals(current) ? 1 : 2;
    }

    /** 主动退出登录 */
    public void clear(Long userId) {
        jdbc.update("UPDATE sys_user SET session_id = NULL WHERE id = ?", userId);
        cache.remove(userId);
    }
}