package com.school.rag.learn;

import com.school.rag.auth.CurrentUserResolver;
import com.school.rag.common.ApiResponse;
import com.school.rag.model.Question;
import com.school.rag.model.Submission;
import com.school.rag.model.User;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 学生学习中心接口。 */
@RestController
@RequestMapping("/api/learn")
public class LearnController {

    private final LearnService learnService;
    private final CurrentUserResolver currentUser;

    public LearnController(LearnService learnService, CurrentUserResolver currentUser) {
        this.learnService = learnService;
        this.currentUser = currentUser;
    }

    @GetMapping("/explain")
    public ApiResponse<Map<String, Object>> explain(@RequestParam String question,
                                                    @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.require(token);
        return ApiResponse.ok(learnService.explain(question));
    }

    @GetMapping("/recommend")
    public ApiResponse<List<Question>> recommend(@RequestParam(required = false) String knowledge,
                                                 @RequestParam(required = false) String subject,
                                                 @RequestParam(defaultValue = "5") int count,
                                                 @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.require(token);
        return ApiResponse.ok(learnService.recommend(knowledge, subject, count));
    }

    @PostMapping("/submit")
    @SuppressWarnings("unchecked")
    public ApiResponse<Map<String, Object>> submit(@RequestBody Map<String, Object> body,
                                                   @RequestHeader(value = "X-Token", required = false) String token) {
        User user = currentUser.require(token);
        Long paperId = body.get("paperId") == null ? null : Long.valueOf(String.valueOf(body.get("paperId")));
        List<Long> ids = new java.util.ArrayList<>();
        Object rawIds = body.get("questionIds");
        if (rawIds instanceof List) {
            for (Object o : (List<Object>) rawIds) {
                ids.add(Long.valueOf(String.valueOf(o)));
            }
        }
        Map<String, String> answers = (Map<String, String>) body.getOrDefault("answers", java.util.Collections.emptyMap());
        return ApiResponse.ok(learnService.submit(user.getId(), paperId, ids, answers));
    }

    @GetMapping("/wrong-book")
    public ApiResponse<Map<String, Object>> wrongBook(@RequestHeader(value = "X-Token", required = false) String token) {
        User user = currentUser.require(token);
        return ApiResponse.ok(learnService.wrongBook(user.getId()));
    }

    @GetMapping("/report")
    public ApiResponse<Map<String, Object>> report(@RequestHeader(value = "X-Token", required = false) String token) {
        User user = currentUser.require(token);
        return ApiResponse.ok(learnService.report(user.getId()));
    }

    @GetMapping("/submissions")
    public ApiResponse<List<Submission>> submissions(@RequestHeader(value = "X-Token", required = false) String token) {
        User user = currentUser.require(token);
        return ApiResponse.ok(learnService.mySubmissions(user.getId()));
    }
}