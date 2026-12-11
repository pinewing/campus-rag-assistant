package com.school.rag.auth;

import com.school.rag.common.BusinessException;
import com.school.rag.model.User;
import com.school.rag.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final TokenService tokenService;

    public AuthService(UserRepository userRepository, TokenService tokenService) {
        this.userRepository = userRepository;
        this.tokenService = tokenService;
    }

    public Map<String, Object> register(String username, String password, String role) {
        checkCredential(username, password);
        if (userRepository.findByUsername(username).isPresent()) {
            throw new BusinessException("用户名已存在");
        }
        User user = new User();
        user.setUsername(username);
        // 核心版明文存储；生产环境应使用 BCrypt 等不可逆哈希
        user.setPassword(password);
        // 公开注册只允许学生；教师、管理员账号由管理端创建，避免自助提权
        user.setRole("student");
        Long id = userRepository.save(user);
        return login(username, password, null);
    }

    public Map<String, Object> login(String username, String password) {
        return login(username, password, null);
    }

    /**
     * 三分端登录：expectedRole 为学生 / 教师 / 管理员入口。
     * 传了入口就必须与账号角色一致，避免学生从教师端或管理端入口登进去。
     */
    public Map<String, Object> login(String username, String password, String expectedRole) {
        checkCredential(username, password);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("用户名或密码错误"));
        if (!user.getPassword().equals(password)) {
            throw new BusinessException("用户名或密码错误");
        }
        if (user.getEnabled() != null && user.getEnabled() == 0) {
            throw new BusinessException("账号已被管理员停用，请联系管理员");
        }
        if (expectedRole != null && !expectedRole.isBlank() && !expectedRole.equals(user.getRole())) {
            throw new BusinessException("该账号属于" + roleName(user.getRole()) + "，请从对应入口登录");
        }
        String token = tokenService.issue(user.getId());
        return buildLoginResult(token, user);
    }

    private String roleName(String role) {
        if ("teacher".equals(role)) {
            return "教师端";
        }
        if ("admin".equals(role)) {
            return "后台管理端";
        }
        return "学生端";
    }

    private void checkCredential(String username, String password) {
        if (username == null || username.isBlank() || username.length() < 3 || username.length() > 20) {
            throw new BusinessException("用户名长度需为 3-20 个字符");
        }
        if (password == null || password.length() < 6 || password.length() > 20) {
            throw new BusinessException("密码长度需为 6-20 个字符");
        }
    }

    private Map<String, Object> buildLoginResult(String token, User user) {
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        result.put("id", user.getId());
        result.put("username", user.getUsername());
        result.put("role", user.getRole());
        return result;
    }
}
