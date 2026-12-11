package com.school.rag.campus;

import com.school.rag.common.BusinessException;
import com.school.rag.model.CampusFaq;
import com.school.rag.model.Ticket;
import com.school.rag.repository.CampusRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 校园服务前台：办事问答检索 + 工单提交与进度查询。
 * 回答来自内置办事问答库（招生、入学、制度、报销、挂失、导航、网络等），不做远程调用。
 */
@Service
public class CampusService {

    private final CampusRepository campusRepository;

    public CampusService(CampusRepository campusRepository) {
        this.campusRepository = campusRepository;
    }

    public List<String> categories() {
        return campusRepository.findCategories();
    }

    public Map<String, Object> search(String query, String category) {
        List<CampusFaq> pool = campusRepository.findFaqs();
        if (category != null && !category.isBlank()) {
            List<CampusFaq> filtered = new ArrayList<>();
            for (CampusFaq f : pool) {
                if (category.equals(f.getCategory())) {
                    filtered.add(f);
                }
            }
            pool = filtered;
        }
        if (query == null || query.isBlank()) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("total", pool.size());
            result.put("items", pool);
            return result;
        }

        List<Map<String, Object>> scored = new ArrayList<>();
        for (CampusFaq f : pool) {
            double score = score(query, f);
            if (score > 0) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", f.getId());
                m.put("category", f.getCategory());
                m.put("question", f.getQuestion());
                m.put("answer", f.getAnswer());
                m.put("score", Math.round(score * 100) / 100.0);
                scored.add(m);
            }
        }
        scored.sort((a, b) -> Double.compare((Double) b.get("score"), (Double) a.get("score")));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", scored.size());
        result.put("items", scored.size() > 5 ? scored.subList(0, 5) : scored);
        if (scored.isEmpty()) {
            result.put("hint", "没有匹配到办事问答，可换个说法（例如“补办校园卡”“差旅报销材料”），或直接提交工单由工作人员处理。");
        }
        return result;
    }

    public Ticket createTicket(Long userId, String category, String content) {
        if (content == null || content.isBlank()) {
            throw new BusinessException("请描述需要办理的事项");
        }
        Ticket t = new Ticket();
        t.setUserId(userId);
        t.setCategory(category == null || category.isBlank() ? "综合咨询" : category);
        t.setContent(content);
        t.setStatus("submitted");
        Long id = campusRepository.saveTicket(t);
        return campusRepository.findTicket(id).orElseThrow(() -> new BusinessException("工单创建失败"));
    }

    public List<Ticket> myTickets(Long userId) {
        return campusRepository.findTicketsByUser(userId);
    }

    public List<Ticket> allTickets() {
        return campusRepository.findAllTickets();
    }

    public Ticket updateTicket(Long id, String status, String reply) {
        Set<String> allowed = Set.of("submitted", "processing", "done", "rejected");
        if (!allowed.contains(status)) {
            throw new BusinessException("状态只能是 submitted / processing / done / rejected");
        }
        campusRepository.findTicket(id).orElseThrow(() -> new BusinessException("工单不存在"));
        campusRepository.updateTicket(id, status, reply);
        return campusRepository.findTicket(id).orElseThrow(() -> new BusinessException("工单更新失败"));
    }

    /** 关键词 + 字面重合打分。 */
    private double score(String query, CampusFaq f) {
        String q = query.trim();
        double s = 0;
        if (f.getQuestion() != null && f.getQuestion().contains(q)) {
            s += 3;
        }
        if (f.getKeywords() != null) {
            for (String kw : f.getKeywords().split("[,，]")) {
                String k = kw.trim();
                if (!k.isEmpty() && q.contains(k)) {
                    s += 1.5;
                }
            }
        }
        if (f.getQuestion() != null) {
            s += overlap(q, f.getQuestion()) * 2;
        }
        return s;
    }

    /** 字符二元组重合比例。 */
    private double overlap(String a, String b) {
        if (a.length() < 2 || b.length() < 2) {
            return 0;
        }
        int hit = 0;
        int total = 0;
        for (int i = 0; i < a.length() - 1; i++) {
            total++;
            if (b.contains(a.substring(i, i + 2))) {
                hit++;
            }
        }
        return total == 0 ? 0 : (double) hit / total;
    }
}