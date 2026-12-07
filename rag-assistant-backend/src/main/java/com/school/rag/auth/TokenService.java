package com.school.rag.auth;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 简易 Token 服务：内存保存 token 与用户的映射。
 * 生产环境应替换为 JWT 或 Redis 会话；当前骨架用内存实现即可跑通。
 */
@Service
public class TokenService {

    private final Map<String, Long> tokenToUser = new ConcurrentHashMap<>();

    public String issue(Long userId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        tokenToUser.put(token, userId);
        return token;
    }

    public Long resolve(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        return tokenToUser.get(token);
    }

    public void revoke(String token) {
        if (token != null) {
            tokenToUser.remove(token);
        }
    }
}
