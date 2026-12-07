package com.school.rag.doc;

import com.school.rag.auth.TokenService;
import com.school.rag.common.ApiResponse;
import com.school.rag.model.Chunk;
import com.school.rag.model.Doc;
import com.school.rag.repository.UserRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
public class DocController {

    private final DocService docService;
    private final TokenService tokenService;
    private final UserRepository userRepository;

    public DocController(DocService docService, TokenService tokenService, UserRepository userRepository) {
        this.docService = docService;
        this.tokenService = tokenService;
        this.userRepository = userRepository;
    }

    @PostMapping("/api/docs/upload")
    public ApiResponse<Doc> upload(@RequestParam("file") MultipartFile file,
                                    @RequestParam(value = "title", required = false) String title,
                                    @RequestHeader(value = "X-Token", required = false) String token) {
        String username = currentUsername(token);
        Doc doc = docService.upload(file, title, username);
        return ApiResponse.ok(doc);
    }

    @GetMapping("/api/docs")
    public ApiResponse<List<Doc>> listDocs() {
        return ApiResponse.ok(docService.listDocs());
    }

    @GetMapping("/api/docs/{id}/chunks")
    public ApiResponse<List<Chunk>> listChunks(@PathVariable Long id) {
        return ApiResponse.ok(docService.listChunks(id));
    }

    private String currentUsername(String token) {
        Long userId = tokenService.resolve(token);
        if (userId == null) {
            throw new com.school.rag.common.BusinessException("未登录或登录已过期");
        }
        return userRepository.findById(userId)
                .map(u -> u.getUsername())
                .orElse("unknown");
    }
}
