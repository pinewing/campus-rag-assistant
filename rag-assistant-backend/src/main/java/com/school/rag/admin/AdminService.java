package com.school.rag.admin;

import com.school.rag.common.BusinessException;
import com.school.rag.model.QaRecord;
import com.school.rag.model.User;
import com.school.rag.repository.ChunkRepository;
import com.school.rag.repository.DocRepository;
import com.school.rag.repository.QaRecordRepository;
import com.school.rag.repository.UserRepository;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 后台管理服务：用户管理、资料管理、问答审计、系统总览。
 * 所有接口均要求当前登录用户角色为 admin。
 */
@Service
public class AdminService {

    private final UserRepository userRepository;
    private final DocRepository docRepository;
    private final ChunkRepository chunkRepository;
    private final QaRecordRepository qaRecordRepository;
    private final Environment environment;

    public AdminService(UserRepository userRepository,
                        DocRepository docRepository,
                        ChunkRepository chunkRepository,
                        QaRecordRepository qaRecordRepository,
                        Environment environment) {
        this.userRepository = userRepository;
        this.docRepository = docRepository;
        this.chunkRepository = chunkRepository;
        this.qaRecordRepository = qaRecordRepository;
        this.environment = environment;
    }

    /** 校验管理员身份，返回当前用户。 */
    public User requireAdmin(User currentUser) {
        if (currentUser == null || !"admin".equals(currentUser.getRole())) {
            throw new BusinessException(403, "无管理员权限");
        }
        return currentUser;
    }

    public List<User> listUsers() {
        return userRepository.findAll();
    }

    public List<User> searchUsers(String keyword, String role) {
        return userRepository.search(keyword, role);
    }

    public void updateRole(Long userId, String role) {
        if (!Set.of("student", "teacher", "admin").contains(role)) {
            throw new BusinessException("角色只能是 student、teacher 或 admin");
        }
        userRepository.findById(userId).orElseThrow(() -> new BusinessException("用户不存在"));
        userRepository.updateRole(userId, role);
    }

    /** 管理员新建账号：学生/教师/管理员，默认密码由管理员指定。 */
    public Map<String, Object> createUser(String username, String password, String role) {
        if (username == null || username.trim().length() < 3 || username.trim().length() > 20) {
            throw new BusinessException("用户名长度需为 3-20 个字符");
        }
        if (password == null || password.length() < 6 || password.length() > 20) {
            throw new BusinessException("密码长度需为 6-20 个字符");
        }
        String r = (role == null || role.isBlank()) ? "student" : role;
        if (!Set.of("student", "teacher", "admin").contains(r)) {
            throw new BusinessException("角色只能是 student、teacher 或 admin");
        }
        if (userRepository.findByUsername(username.trim()).isPresent()) {
            throw new BusinessException("用户名已存在");
        }
        User user = new User();
        user.setUsername(username.trim());
        user.setPassword(password);
        user.setRole(r);
        Long id = userRepository.save(user);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("username", user.getUsername());
        result.put("role", r);
        return result;
    }

    public void resetPassword(Long userId, String password) {
        if (password == null || password.length() < 6 || password.length() > 20) {
            throw new BusinessException("密码长度需为 6-20 个字符");
        }
        userRepository.findById(userId).orElseThrow(() -> new BusinessException("用户不存在"));
        userRepository.updatePassword(userId, password);
    }

    /** 停用/启用账号；不允许停用最后一个管理员。 */
    public void setEnabled(Long operatorId, Long userId, boolean enabled) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        if (!enabled && operatorId != null && operatorId.equals(userId)) {
            throw new BusinessException("不能停用当前登录的管理员账号");
        }
        if (!enabled && "admin".equals(user.getRole()) && userRepository.countByRole("admin") <= 1) {
            throw new BusinessException("至少要保留一个管理员账号");
        }
        userRepository.updateEnabled(userId, enabled ? 1 : 0);
    }

    public void deleteUser(Long operatorId, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        if (operatorId != null && operatorId.equals(userId)) {
            throw new BusinessException("不能删除当前登录的管理员账号");
        }
        if ("admin".equals(user.getRole()) && userRepository.countByRole("admin") <= 1) {
            throw new BusinessException("至少要保留一个管理员账号");
        }
        userRepository.deleteById(userId);
    }

    public List<com.school.rag.model.Doc> listDocs(String status) {
        if (status == null || status.isBlank()) {
            return docRepository.findAll();
        }
        return docRepository.findByStatus(status);
    }

    public void reviewDoc(Long docId, String status) {
        if (!Set.of("approved", "rejected").contains(status)) {
            throw new BusinessException("审核状态只能是 approved 或 rejected");
        }
        docRepository.findById(docId).orElseThrow(() -> new BusinessException("资料不存在"));
        docRepository.updateStatus(docId, status);
    }

    /** 删除资料连同其切片：删除后不再被检索引用。 */
    public void deleteDoc(Long docId) {
        docRepository.findById(docId).orElseThrow(() -> new BusinessException("资料不存在"));
        chunkRepository.deleteByDocId(docId);
        docRepository.deleteById(docId);
    }

    public Map<String, Object> stats() {
        Map<String, Object> result = new HashMap<>();
        result.put("userCount", userRepository.findAll().size());
        result.put("docCount", docRepository.findAll().size());
        result.put("pendingCount", docRepository.findByStatus("pending").size());
        result.put("approvedCount", docRepository.findByStatus("approved").size());
        result.put("rejectedCount", docRepository.findByStatus("rejected").size());
        result.put("chunkCount", chunkRepository.count());
        result.put("qaCount", qaRecordRepository.count());
        return result;
    }

    public List<QaRecord> recentQa(int limit) {
        return qaRecordRepository.findRecent(limit);
    }

    /** 管理端总览：用户/资料/切片 + 近 7 天问答指标 + 当前模型运行模式。 */
    public Map<String, Object> overview() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userCount", userRepository.findAll().size());
        result.put("studentCount", userRepository.countByRole("student"));
        result.put("teacherCount", userRepository.countByRole("teacher"));
        result.put("adminCount", userRepository.countByRole("admin"));
        result.put("docCount", docRepository.findAll().size());
        result.put("pendingCount", docRepository.findByStatus("pending").size());
        result.put("approvedCount", docRepository.findByStatus("approved").size());
        result.put("chunkCount", chunkRepository.count());

        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> week = qaRecordRepository.metrics(now.minusDays(7), now.plusDays(1));
        Map<String, Object> today = qaRecordRepository.metrics(now.minusDays(1), now.plusDays(1));
        Map<String, Object> review = qaRecordRepository.reviewStats(now.minusDays(30), now.plusDays(1));

        int total = toInt(week.get("total"));
        int good = toInt(week.get("good"));
        int bad = toInt(week.get("bad"));
        int handoff = toInt(week.get("handoff"));
        int rated = good + bad;

        result.put("qaToday", toInt(today.get("total")));
        result.put("qaWeek", total);
        result.put("qaAll", qaRecordRepository.count());
        result.put("goodCount", good);
        result.put("badCount", bad);
        result.put("handoffCount", handoff);
        result.put("handoffRate", total == 0 ? 0.0 : round1(handoff * 100.0 / total));
        result.put("satisfaction", rated == 0 ? null : round1(good * 100.0 / rated));
        int reviewed = toInt(review.get("total"));
        result.put("reviewedCount", reviewed);
        result.put("accuracy", reviewed == 0 ? null : round1(toInt(review.get("accurate")) * 100.0 / reviewed));

        boolean llmEnabled = Boolean.parseBoolean(environment.getProperty("llm.enabled", "false"));
        String key = environment.getProperty("llm.api-key", "");
        Map<String, Object> llm = new LinkedHashMap<>();
        llm.put("enabled", llmEnabled);
        llm.put("mode", llmEnabled ? "远程大模型" : "本地兜底（内置知识库 + 检索摘要）");
        llm.put("model", environment.getProperty("llm.model", "-"));
        llm.put("keyConfigured", key != null && !key.isBlank());
        result.put("llm", llm);

        result.put("topK", environment.getProperty("rag.top-k", "3"));
        result.put("chunkSize", environment.getProperty("rag.chunk-size", "300"));
        return result;
    }

    /** 问答审计：按关键词搜最近的问答记录，带提问人、评价与转人工标记。 */
    public List<Map<String, Object>> searchQa(String keyword, int limit) {
        return qaRecordRepository.searchForAdmin(keyword, limit);
    }

    private int toInt(Object o) {
        return o instanceof Number ? ((Number) o).intValue() : 0;
    }

    private double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }
}