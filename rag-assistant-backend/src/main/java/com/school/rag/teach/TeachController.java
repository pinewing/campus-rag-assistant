package com.school.rag.teach;

import com.school.rag.auth.CurrentUserResolver;
import com.school.rag.common.ApiResponse;
import com.school.rag.model.Paper;
import com.school.rag.model.Question;
import com.school.rag.model.User;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 教师工作台接口：仅 teacher / admin 可访问。 */
@RestController
@RequestMapping("/api/teach")
public class TeachController {

    private final TeachService teachService;
    private final CurrentUserResolver currentUser;

    public TeachController(TeachService teachService, CurrentUserResolver currentUser) {
        this.teachService = teachService;
        this.currentUser = currentUser;
    }

    @PostMapping("/lesson-plan")
    public ApiResponse<Map<String, Object>> lessonPlan(@RequestBody Map<String, Object> body,
                                                       @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        int minutes = body.get("minutes") == null ? 45 : Integer.parseInt(String.valueOf(body.get("minutes")));
        return ApiResponse.ok(teachService.lessonPlan(str(body, "subject"), str(body, "topic"), minutes));
    }

    @PostMapping("/syllabus")
    public ApiResponse<Map<String, Object>> syllabus(@RequestBody Map<String, Object> body,
                                                     @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        int weeks = body.get("weeks") == null ? 16 : Integer.parseInt(String.valueOf(body.get("weeks")));
        return ApiResponse.ok(teachService.syllabus(str(body, "course"), weeks));
    }

    @PostMapping("/courseware")
    public ApiResponse<Map<String, Object>> courseware(@RequestBody Map<String, Object> body,
                                                       @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        return ApiResponse.ok(teachService.courseware(str(body, "subject"), str(body, "topic")));
    }

    @GetMapping("/questions")
    public ApiResponse<List<Question>> questions(@RequestParam(required = false) String subject,
                                                 @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        return ApiResponse.ok(teachService.listQuestions(subject));
    }

    @PostMapping("/questions")
    public ApiResponse<Question> addQuestion(@RequestBody Question question,
                                             @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        return ApiResponse.ok(teachService.addQuestion(question));
    }

    @PostMapping("/papers")
    public ApiResponse<Map<String, Object>> createPaper(@RequestBody Map<String, Object> body,
                                                        @RequestHeader(value = "X-Token", required = false) String token) {
        User user = currentUser.requireRole(token, "teacher", "admin");
        int single = body.get("singleCount") == null ? 5 : Integer.parseInt(String.valueOf(body.get("singleCount")));
        int judge = body.get("judgeCount") == null ? 3 : Integer.parseInt(String.valueOf(body.get("judgeCount")));
        int shortQ = body.get("shortCount") == null ? 1 : Integer.parseInt(String.valueOf(body.get("shortCount")));
        return ApiResponse.ok(teachService.createPaper(str(body, "title"), str(body, "subject"),
                str(body, "difficulty"), single, judge, shortQ, user.getUsername()));
    }

    @GetMapping("/papers")
    public ApiResponse<List<Paper>> papers(@RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        return ApiResponse.ok(teachService.listPapers());
    }

    @GetMapping("/papers/{id}")
    public ApiResponse<Map<String, Object>> paperDetail(@PathVariable Long id,
                                                        @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        return ApiResponse.ok(teachService.paperDetail(id));
    }

    @GetMapping("/papers/{id}/submissions")
    public ApiResponse<List<Map<String, Object>>> paperSubmissions(@PathVariable Long id,
                                                                   @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        return ApiResponse.ok(teachService.paperSubmissions(id));
    }

    @PostMapping("/submissions/{id}/confirm")
    @SuppressWarnings("unchecked")
    public ApiResponse<Map<String, Object>> confirm(@PathVariable Long id,
                                                    @RequestBody(required = false) Map<String, Object> body,
                                                    @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        Map<String, Integer> overrides = new java.util.HashMap<>();
        if (body != null && body.get("scores") instanceof Map) {
            ((Map<String, Object>) body.get("scores")).forEach((k, v) ->
                    overrides.put(k, Integer.parseInt(String.valueOf(v))));
        }
        return ApiResponse.ok(teachService.confirmGrade(id, overrides));
    }

    @GetMapping("/class-stats")
    public ApiResponse<Map<String, Object>> classStats(@RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        return ApiResponse.ok(teachService.classStats());
    }

    /** 课中看板：近 N 天（默认今天）高频问题，供老师调整讲授重点。 */
    @GetMapping("/hot-questions")
    public ApiResponse<Map<String, Object>> hotQuestions(@RequestParam(required = false) Integer days,
                                                         @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        return ApiResponse.ok(teachService.hotQuestions(days == null ? 1 : days));
    }

    /** 每周导出提问日志（CSV，带 BOM，Excel 直接打开不乱码）。 */
    @GetMapping("/question-log")
    public ResponseEntity<byte[]> questionLog(@RequestParam(required = false) Integer days,
                                              @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        int d = days == null ? 7 : days;
        String csv = "\ufeff" + teachService.questionLogCsv(d);
        String name = "提问日志-近" + d + "天-" + java.time.LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_TYPE, "text/csv; charset=UTF-8")
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"question-log.csv\"; filename*=UTF-8''"
                                + java.net.URLEncoder.encode(name, java.nio.charset.StandardCharsets.UTF_8))
                .body(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** 答疑入口地址：本机与局域网地址，供老师生成课前/作业里的二维码。 */
    @GetMapping("/entry-info")
    public ApiResponse<Map<String, Object>> entryInfo(@RequestParam(required = false) String port,
                                                      @RequestHeader(value = "X-Token", required = false) String token) {
        currentUser.requireRole(token, "teacher", "admin");
        return ApiResponse.ok(teachService.entryInfo(port));
    }

    private String str(Map<String, Object> body, String key) {
        Object v = body.get(key);
        return v == null ? null : String.valueOf(v);
    }
}