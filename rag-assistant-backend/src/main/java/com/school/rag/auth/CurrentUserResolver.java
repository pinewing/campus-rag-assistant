package com.school.rag.auth;

import com.school.rag.common.BusinessException;
import com.school.rag.model.User;
import com.school.rag.repository.UserRepository;
import org.springframework.stereotype.Component;

/** 从请求头 X-Token 解析当前登录用户，统一鉴权入口。 */
@Component
public class CurrentUserResolver {

    private final TokenService tokenService;
    private final UserRepository userRepository;

    public CurrentUserResolver(TokenService tokenService, UserRepository userRepository) {
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    public User require(String token) {
        Long userId = tokenService.resolve(token);
        if (userId == null) {
            throw new BusinessException(401, "未登录或登录已过期");
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(401, "用户不存在"));
    }

    public User requireRole(String token, String... roles) {
        User user = require(token);
        for (String r : roles) {
            if (r.equals(user.getRole())) {
                return user;
            }
        }
        throw new BusinessException(403, "当前角色无权访问该功能");
    }
}