package com.school.rag.admin;

import com.school.rag.auth.TokenService;
import com.school.rag.common.ApiResponse;
import com.school.rag.common.BusinessException;
import com.school.rag.model.QaRecord;
import com.school.rag.model.User;
import com.school.rag.repository.UserRepository;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 管理端接口：总览、用户管理、资料管理、问答审计。
 * 统一要求请求头 X-Token 对应用户角色为 admin。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;
    private final TokenService tokenService;
    private final UserRepository userRepository;

    public AdminController(AdminService adminService,
                           TokenService tokenService,
                           UserRepository userRepository) {
        this.adminService = adminService;
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    private User currentAdmin(String token) {
        Long userId = tokenService.resolve(token);
        if (userId == null) {
            throw new BusinessException(401, "未登录或登录已过期");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException(401, "用户不存在"));
        return adminService.requireAdmin(user);
    }

    /** 管理端总览看板。 */
    @GetMapping("/overview")
    public ApiResponse<Map<String, Object>> overview(@RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        return ApiResponse.ok(adminService.overview());
    }

    @GetMapping("/users")
    public ApiResponse<List<Map<String, Object>>> users(@RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String role,
                                                        @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        List<Map<String, Object>> list = adminService.searchUsers(keyword, role).stream().map(u -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("role", u.getRole());
            m.put("enabled", u.getEnabled() == null ? 1 : u.getEnabled());
            m.put("createdAt", u.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
        return ApiResponse.ok(list);
    }

    /** 新建账号（学生/教师/管理员）。 */
    @PostMapping("/users")
    public ApiResponse<Map<String, Object>> createUser(@RequestBody Map<String, String> body,
                                                       @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        return ApiResponse.ok(adminService.createUser(body.get("username"), body.get("password"), body.get("role")));
    }

    @PutMapping("/users/{id}/role")
    public ApiResponse<Void> updateRole(@PathVariable Long id,
                                        @RequestBody Map<String, String> body,
                                        @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        adminService.updateRole(id, body.get("role"));
        return ApiResponse.ok(null);
    }

    @PutMapping("/users/{id}/password")
    public ApiResponse<Void> resetPassword(@PathVariable Long id,
                                           @RequestBody Map<String, String> body,
                                           @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        adminService.resetPassword(id, body.get("password"));
        return ApiResponse.ok(null);
    }

    @PutMapping("/users/{id}/status")
    public ApiResponse<Void> setEnabled(@PathVariable Long id,
                                        @RequestBody Map<String, Object> body,
                                        @RequestHeader(value = "X-Token", required = false) String token) {
        User admin = currentAdmin(token);
        boolean enabled = Boolean.parseBoolean(String.valueOf(body.get("enabled")));
        adminService.setEnabled(admin.getId(), id, enabled);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/users/{id}")
    public ApiResponse<Void> deleteUser(@PathVariable Long id,
                                        @RequestHeader(value = "X-Token", required = false) String token) {
        User admin = currentAdmin(token);
        adminService.deleteUser(admin.getId(), id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/docs")
    public ApiResponse<List<com.school.rag.model.Doc>> docs(@RequestParam(required = false) String status,
                                                           @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        return ApiResponse.ok(adminService.listDocs(status));
    }

    @PutMapping("/docs/{id}/review")
    public ApiResponse<Void> review(@PathVariable Long id,
                                     @RequestBody Map<String, String> body,
                                     @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        adminService.reviewDoc(id, body.get("status"));
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/docs/{id}")
    public ApiResponse<Void> deleteDoc(@PathVariable Long id,
                                        @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        adminService.deleteDoc(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats(@RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        return ApiResponse.ok(adminService.stats());
    }

    @GetMapping("/qa")
    public ApiResponse<List<Map<String, Object>>> qa(@RequestParam(required = false) String keyword,
                                                     @RequestParam(defaultValue = "20") int limit,
                                                     @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        return ApiResponse.ok(adminService.searchQa(keyword, limit));
    }

    /** 兼容旧页面：最近问答（结构化）。 */
    @GetMapping("/qa-recent")
    public ApiResponse<List<QaRecord>> recentQa(@RequestParam(defaultValue = "10") int limit,
                                                @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        return ApiResponse.ok(adminService.recentQa(limit));
    }
}