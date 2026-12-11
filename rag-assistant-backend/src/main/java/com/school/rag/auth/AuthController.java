package com.school.rag.auth;

import com.school.rag.common.ApiResponse;
import com.school.rag.model.User;
import com.school.rag.repository.UserRepository;
import com.school.rag.auth.TokenService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final TokenService tokenService;

    public AuthController(AuthService authService, UserRepository userRepository, TokenService tokenService) {
        this.authService = authService;
        this.userRepository = userRepository;
        this.tokenService = tokenService;
    }

    @PostMapping("/api/auth/register")
    public ApiResponse<Map<String, Object>> register(@RequestBody Map<String, String> body) {
        Map<String, Object> result = authService.register(
                body.get("username"), body.get("password"), body.get("role"));
        return ApiResponse.ok(result);
    }

    @PostMapping("/api/auth/login")
    public ApiResponse<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        Map<String, Object> result = authService.login(
                body.get("username"), body.get("password"), body.get("role"));
        return ApiResponse.ok(result);
    }

    @GetMapping("/api/user/me")
    public ApiResponse<Map<String, Object>> me(@RequestHeader(value = "X-Token", required = false) String token) {
        Long userId = tokenService.resolve(token);
        if (userId == null) {
            return ApiResponse.fail("未登录或登录已过期");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        Map<String, Object> info = Map.of(
                "id", user.getId(),
                "username", user.getUsername(),
                "role", user.getRole());
        return ApiResponse.ok(info);
    }
}
