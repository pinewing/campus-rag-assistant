package com.school.rag.admin;

import com.school.rag.common.BusinessException;
import com.school.rag.model.QaRecord;
import com.school.rag.model.User;
import com.school.rag.repository.ChunkRepository;
import com.school.rag.repository.DocRepository;
import com.school.rag.repository.QaRecordRepository;
import com.school.rag.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 后台管理服务：用户管理、资料审核、问答统计。
 * 所有接口均要求当前登录用户角色为 admin。
 */
@Service
public class AdminService {

    private final UserRepository userRepository;
    private final DocRepository docRepository;
    private final ChunkRepository chunkRepository;
    private final QaRecordRepository qaRecordRepository;

    public AdminService(UserRepository userRepository,
                        DocRepository docRepository,
                        ChunkRepository chunkRepository,
                        QaRecordRepository qaRecordRepository) {
        this.userRepository = userRepository;
        this.docRepository = docRepository;
        this.chunkRepository = chunkRepository;
        this.qaRecordRepository = qaRecordRepository;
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

    public void updateRole(Long userId, String role) {
        if (!Set.of("student", "teacher", "admin").contains(role)) {
            throw new BusinessException("角色只能是 student、teacher 或 admin");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessException("用户不存在"));
        if ("admin".equals(role) && !"admin".equals(user.getRole())) {
            // 允许提升角色；降级时不限制
        }
        userRepository.updateRole(userId, role);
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
}
