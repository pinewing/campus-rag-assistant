package com.school.rag.chat;

import com.school.rag.auth.TokenService;
import com.school.rag.common.ApiResponse;
import com.school.rag.common.BusinessException;
import com.school.rag.model.QaRecord;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class ChatController {

    private final ChatService chatService;
    private final TokenService tokenService;

    public ChatController(ChatService chatService, TokenService tokenService) {
        this.chatService = chatService;
        this.tokenService = tokenService;
    }

    @PostMapping("/api/chat/ask")
    public ApiResponse<Map<String, Object>> ask(@RequestBody Map<String, String> body,
                                                 @RequestHeader(value = "X-Token", required = false) String token) {
        Long userId = requireUserId(token);
        boolean useRemoteLlm = Boolean.parseBoolean(body.get("useRemoteLlm"));
        return ApiResponse.ok(chatService.ask(userId, body.get("question"), useRemoteLlm));
    }

    @GetMapping("/api/chat/history")
    public ApiResponse<List<QaRecord>> history(@RequestHeader(value = "X-Token", required = false) String token) {
        Long userId = requireUserId(token);
        return ApiResponse.ok(chatService.history(userId));
    }

    /** 学生评价回答：body {qaId, rating(1/-1), comment} */
    @PostMapping("/api/chat/feedback")
    public ApiResponse<String> feedback(@RequestBody Map<String, Object> body,
                                        @RequestHeader(value = "X-Token", required = false) String token) {
        Long userId = requireUserId(token);
        Long qaId = Long.parseLong(String.valueOf(body.get("qaId")));
        int rating = Integer.parseInt(String.valueOf(body.getOrDefault("rating", "0")));
        String comment = body.get("comment") == null ? null : String.valueOf(body.get("comment"));
        chatService.feedback(userId, qaId, rating, comment);
        return ApiResponse.ok("已记录，感谢反馈");
    }

    /** 转人工：body {qaId, reason} */
    @PostMapping("/api/chat/handoff")
    public ApiResponse<String> handoff(@RequestBody Map<String, Object> body,
                                       @RequestHeader(value = "X-Token", required = false) String token) {
        Long userId = requireUserId(token);
        Long qaId = Long.parseLong(String.valueOf(body.get("qaId")));
        String reason = body.get("reason") == null ? "学生点选转人工" : String.valueOf(body.get("reason"));
        chatService.handoff(userId, qaId, reason);
        return ApiResponse.ok("已转给任课老师，请留意课堂答疑或私信");
    }

    private Long requireUserId(String token) {
        Long userId = tokenService.resolve(token);
        if (userId == null) {
            throw new BusinessException("未登录或登录已过期");
        }
        return userId;
    }
}
