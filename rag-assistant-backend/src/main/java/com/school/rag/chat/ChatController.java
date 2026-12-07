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

    private Long requireUserId(String token) {
        Long userId = tokenService.resolve(token);
        if (userId == null) {
            throw new BusinessException("未登录或登录已过期");
        }
        return userId;
    }
}
