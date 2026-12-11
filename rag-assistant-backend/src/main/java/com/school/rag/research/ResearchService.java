package com.school.rag.research;

import com.school.rag.common.BusinessException;
import com.school.rag.model.RefDoc;
import com.school.rag.repository.RefRepository;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 科研与写作辅助：示例文献检索、GB/T 7714 引文生成、参考文献格式检查、论文润色。
 * 文献库为示例数据；润色为规则级处理，接入大模型后可升级为语义级改写。
 */
@Service
public class ResearchService {

    private final RefRepository refRepository;

    public ResearchService(RefRepository refRepository) {
        this.refRepository = refRepository;
    }

    public Map<String, Object> search(String query, String kind) {
        List<RefDoc> pool = refRepository.findAll();
        if (kind != null && !kind.isBlank()) {
            List<RefDoc> filtered = new ArrayList<>();
            for (RefDoc d : pool) {
                if (kind.equals(d.getKind())) {
                    filtered.add(d);
                }
            }
            pool = filtered;
        }

        if (query == null || query.isBlank()) {
            Map<String, Object> all = new LinkedHashMap<>();
            all.put("total", pool.size());
            all.put("items", pool);
            all.put("note", "当前为内置示例文献库，用于演示检索与引文格式；接入学校图书馆或学术数据库后可检索真实文献。");
            return all;
        }

        List<Map<String, Object>> scored = new ArrayList<>();
        for (RefDoc d : pool) {
            double s = score(query, d);
            if (s > 0.05) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", d.getId());
                m.put("title", d.getTitle());
                m.put("authors", d.getAuthors());
                m.put("year", d.getYear());
                m.put("source", d.getSource());
                m.put("kind", d.getKind());
                m.put("abstractText", d.getAbstractText());
                m.put("score", Math.round(s * 100) / 100.0);
                m.put("citation", citation(d.getAuthors(), d.getTitle(), d.getYear(), d.getSource(), d.getKind()));
                scored.add(m);
            }
        }
        scored.sort((a, b) -> Double.compare((Double) b.get("score"), (Double) a.get("score")));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", scored.size());
        result.put("items", scored.size() > 8 ? scored.subList(0, 8) : scored);
        result.put("note", "检索自内置示例文献库（10 条），非真实学术数据库；用于演示检索排序与引文导出。");
        return result;
    }

    /** 生成 GB/T 7714 风格引文。 */
    public String citation(String authors, String title, Integer year, String source, String kind) {
        if (title == null || title.isBlank()) {
            throw new BusinessException("题名不能为空");
        }
        String a = authors == null || authors.isBlank() ? "佚名" : authors.trim();
        String marker = marker(kind);
        String src = source == null ? "" : source.trim();
        StringBuilder sb = new StringBuilder();
        sb.append(a).append(". ").append(title.trim()).append("[").append(marker).append("]. ");
        if (!src.isEmpty()) {
            sb.append(src);
        }
        if (year != null) {
            sb.append(", ").append(year);
        }
        sb.append(".");
        return sb.toString();
    }

    /** 参考文献格式检查：类型标识、年份、重复、标点。 */
    public Map<String, Object> check(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("请粘贴需要检查的参考文献列表");
        }
        String[] lines = text.split("\\r?\\n");
        List<Map<String, Object>> issues = new ArrayList<>();
        Map<String, Integer> seen = new LinkedHashMap<>();
        int index = 0;

        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) {
                continue;
            }
            index++;
            if (!line.matches(".*\\[(J|M|C|D|N|R|S|P|Z)\\]\\s*\\..*")) {
                issues.add(issue(index, "缺少文献类型标识", "题名后应有 [J] 期刊、[M] 专著、[C] 会议、[D] 学位论文等标识", line));
            }
            if (!line.matches(".*(19|20)\\d{2}.*")) {
                issues.add(issue(index, "缺少出版年份", "GB/T 7714 要求给出出版年，如 2024", line));
            }
            if (!line.endsWith(".")) {
                issues.add(issue(index, "结尾缺少句点", "每条文献应以英文句点结束", line));
            }
            String key = line.replaceAll("\\s", "").toLowerCase();
            if (seen.containsKey(key)) {
                issues.add(issue(index, "重复条目", "与第 " + seen.get(key) + " 条完全重复，应删除", line));
            } else {
                seen.put(key, index);
            }
            if (line.contains(",,") || line.contains("，，") || line.contains("  ")) {
                issues.add(issue(index, "多余标点或空格", "检查逗号与空格是否规范", line));
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", index);
        result.put("issueCount", issues.size());
        result.put("issues", issues);
        result.put("note", index == 0 ? "没有识别到有效条目，请一行一条粘贴。" : "检查依据 GB/T 7714-2015 的常见要求，最终格式请以学校或期刊模板为准。");
        return result;
    }

    /** 规则级润色：口语替换、长句拆分、连接词优化。 */
    public Map<String, Object> polish(String text) {
        if (text == null || text.isBlank()) {
            throw new BusinessException("请粘贴需要润色的段落");
        }
        String t = text.trim();
        List<String> notes = new ArrayList<>();

        Map<String, String> replace = new LinkedHashMap<>();
        replace.put("我觉得", "本文认为");
        replace.put("很多", "较多");
        replace.put("但是", "然而");
        replace.put("所以", "因此");
        replace.put("差不多", "大致相同");
        replace.put("非常", "较为");
        replace.put("搞", "开展");
        replace.put("东西", "内容");
        replace.put("不好", "欠佳");
        for (Map.Entry<String, String> e : replace.entrySet()) {
            if (t.contains(e.getKey())) {
                t = t.replace(e.getKey(), e.getValue());
                notes.add("口语化表达「" + e.getKey() + "」已替换为「" + e.getValue() + "」");
            }
        }

        StringBuilder sb = new StringBuilder();
        int split = 0;
        for (String sentence : t.split("(?<=[。！？])")) {
            String s = sentence.trim();
            if (s.isEmpty()) {
                continue;
            }
            if (s.length() > 70) {
                int cut = s.indexOf('，', 35);
                if (cut > 0) {
                    s = s.substring(0, cut + 1) + "同时，" + s.substring(cut + 1);
                    split++;
                }
            }
            sb.append(s);
        }
        if (split > 0) {
            notes.add("已将 " + split + " 处过长句拆分为更易读的结构");
        }
        if (notes.isEmpty()) {
            notes.add("未发现明显口语化表达，文本结构基本通顺。");
        }
        notes.add("说明：当前为规则级润色，不做语义改写与学术翻译；接入大模型后可提供进一步的语言优化。");

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("original", text);
        result.put("polished", sb.toString());
        result.put("notes", notes);
        return result;
    }

    private Map<String, Object> issue(int index, String type, String tip, String line) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("index", index);
        m.put("type", type);
        m.put("tip", tip);
        m.put("line", line.length() > 60 ? line.substring(0, 60) + "…" : line);
        return m;
    }

    private String marker(String kind) {
        if (kind == null) {
            return "J";
        }
        switch (kind) {
            case "book": return "M";
            case "conference": return "C";
            case "thesis": return "D";
            default: return "J";
        }
    }

    private double score(String query, RefDoc d) {
        String q = query.trim().toLowerCase();
        double s = 0;
        if (d.getTitle() != null && d.getTitle().toLowerCase().contains(q)) {
            s += 3;
        }
        if (d.getKeywords() != null) {
            for (String kw : d.getKeywords().split("[,，]")) {
                String k = kw.trim().toLowerCase();
                if (!k.isEmpty() && (q.contains(k) || k.contains(q))) {
                    s += 1.2;
                }
            }
        }
        if (d.getAbstractText() != null && d.getAbstractText().toLowerCase().contains(q)) {
            s += 1;
        }
        s += overlap(q, (d.getTitle() == null ? "" : d.getTitle()) + (d.getKeywords() == null ? "" : d.getKeywords()));
        return s;
    }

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