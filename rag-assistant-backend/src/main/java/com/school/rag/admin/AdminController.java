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

    @GetMapping("/users")
    public ApiResponse<List<Map<String, Object>>> users(@RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        List<Map<String, Object>> list = adminService.listUsers().stream().map(u -> {
            Map<String, Object> m = new HashMap<>();
            m.put("id", u.getId());
            m.put("username", u.getUsername());
            m.put("role", u.getRole());
            m.put("createdAt", u.getCreatedAt());
            return m;
        }).collect(Collectors.toList());
        return ApiResponse.ok(list);
    }

    @PutMapping("/users/{id}/role")
    public ApiResponse<Void> updateRole(@PathVariable Long id,
                                        @RequestBody Map<String, String> body,
                                        @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        adminService.updateRole(id, body.get("role"));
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

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats(@RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        return ApiResponse.ok(adminService.stats());
    }

    @GetMapping("/qa")
    public ApiResponse<List<QaRecord>> qa(@RequestParam(defaultValue = "10") int limit,
                                          @RequestHeader(value = "X-Token", required = false) String token) {
        currentAdmin(token);
        return ApiResponse.ok(adminService.recentQa(limit));
    }
}
