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
        user.setRole(role == null || role.isBlank() ? "student" : role);
        Long id = userRepository.save(user);
        return login(username, password);
    }

    public Map<String, Object> login(String username, String password) {
        checkCredential(username, password);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new BusinessException("用户名或密码错误"));
        if (!user.getPassword().equals(password)) {
            throw new BusinessException("用户名或密码错误");
        }
        if (user.getEnabled() != null && user.getEnabled() == 0) {
            throw new BusinessException("账号已被管理员停用，请联系管理员");
        }
        String token = tokenService.issue(user.getId());
        return buildLoginResult(token, user);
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
