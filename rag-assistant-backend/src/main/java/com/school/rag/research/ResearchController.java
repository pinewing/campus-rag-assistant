package com.school.rag.research;

import com.school.rag.auth.CurrentUserResolver;
import com.school.rag.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 科研与写作辅助接口。 */
@RestController
@RequestMapping("/api/research")
public class ResearchController {

    private final ResearchService researchService;
    private final CurrentUserResolver currentUser;

    public ResearchController(ResearchService researchService, CurrentUserResolver currentUser) {
        this.researchService = researchService;
        this.currentUser = currentUser;
    }

    @GetMapping("/search")
    public ApiResponse<Map<String, Object>> search(@RequestParam(required = false) String q,
                                                   @RequestParam(required = false) String kind,
                                                   @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.require(token);
        return ApiResponse.ok(researchService.search(q, kind));
    }

    @PostMapping("/citation")
    public ApiResponse<String> citation(@RequestBody Map<String, String> body,
                                        @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.require(token);
        Integer year = body.get("year") == null || body.get("year").isBlank()
                ? null : Integer.valueOf(body.get("year"));
        return ApiResponse.ok(researchService.citation(body.get("authors"), body.get("title"),
                year, body.get("source"), body.get("kind")));
    }

    @PostMapping("/check")
    public ApiResponse<Map<String, Object>> check(@RequestBody Map<String, String> body,
                                                  @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.require(token);
        return ApiResponse.ok(researchService.check(body.get("text")));
    }

    @PostMapping("/polish")
    public ApiResponse<Map<String, Object>> polish(@RequestBody Map<String, String> body,
                                                   @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.require(token);
        return ApiResponse.ok(researchService.polish(body.get("text")));
    }
}