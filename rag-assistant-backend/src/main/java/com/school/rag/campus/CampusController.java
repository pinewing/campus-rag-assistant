package com.school.rag.campus;

import com.school.rag.auth.CurrentUserResolver;
import com.school.rag.common.ApiResponse;
import com.school.rag.model.Ticket;
import com.school.rag.model.User;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 校园服务前台接口：办事问答、工单提交与进度。 */
@RestController
@RequestMapping("/api/campus")
public class CampusController {

    private final CampusService campusService;
    private final CurrentUserResolver currentUser;

    public CampusController(CampusService campusService, CurrentUserResolver currentUser) {
        this.campusService = campusService;
        this.currentUser = currentUser;
    }

    @GetMapping("/categories")
    public ApiResponse<List<String>> categories(@RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.require(token);
        return ApiResponse.ok(campusService.categories());
    }

    @GetMapping("/faq")
    public ApiResponse<Map<String, Object>> faq(@RequestParam(required = false) String q,
                                                @RequestParam(required = false) String category,
                                                @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.require(token);
        return ApiResponse.ok(campusService.search(q, category));
    }

    @PostMapping("/tickets")
    public ApiResponse<Ticket> createTicket(@RequestBody Map<String, String> body,
                                            @RequestHeader(value = "X-Token", required = false) String token) {
        User user = currentUser.require(token);
        return ApiResponse.ok(campusService.createTicket(user.getId(), body.get("category"), body.get("content")));
    }

    @GetMapping("/tickets")
    public ApiResponse<List<Ticket>> myTickets(@RequestHeader(value = "X-Token", required = false) String token) {
        User user = currentUser.require(token);
        return ApiResponse.ok(campusService.myTickets(user.getId()));
    }

    @GetMapping("/tickets/all")
    public ApiResponse<List<Ticket>> allTickets(@RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "admin");
        return ApiResponse.ok(campusService.allTickets());
    }

    @PutMapping("/tickets/{id}")
    public ApiResponse<Ticket> updateTicket(@PathVariable Long id,
                                            @RequestBody Map<String, String> body,
                                            @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "admin");
        return ApiResponse.ok(campusService.updateTicket(id, body.get("status"), body.get("reply")));
    }
}