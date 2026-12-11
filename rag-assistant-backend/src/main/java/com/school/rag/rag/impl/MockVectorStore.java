package com.school.rag.rag.impl;

import com.school.rag.model.Chunk;
import com.school.rag.model.Doc;
import com.school.rag.repository.ChunkRepository;
import com.school.rag.repository.DocRepository;
import com.school.rag.rag.VectorStore;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Mock 检索实现：基于字符二元组重合度召回，模拟向量相似度排序。
 * 流程与真实向量库一致：取出候选切片 → 打分排序 → 返回 TopK。
 * 仅检索审核通过（approved）的资料切片。
 */
@Component
public class MockVectorStore implements VectorStore {

    /** 最低相关度：低于该分数认为与问题无关，不返回。 */
    private static final double MIN_SCORE = 0.10;

    /** 相对最高分的最低比例：明显弱于最佳匹配的切片丢弃。 */
    private static final double RELATIVE_CUTOFF = 0.40;

    /** 提问二元词的最低覆盖率：低于该比例说明只是个别词碰巧命中。 */
    private static final double MIN_COVERAGE = 0.5;

    private final ChunkRepository chunkRepository;
    private final DocRepository docRepository;

    public MockVectorStore(ChunkRepository chunkRepository, DocRepository docRepository) {
        this.chunkRepository = chunkRepository;
        this.docRepository = docRepository;
    }

    @Override
    public List<Chunk> search(float[] queryEmbedding, String queryText, int topK) {
        Set<Long> approvedDocIds = docRepository.findByStatus("approved").stream()
                .map(Doc::getId)
                .collect(Collectors.toSet());
        // 习题集类资料只作为练习补充，不抢讲义/问答的位置
        Set<Long> exerciseDocIds = docRepository.findByStatus("approved").stream()
                .filter(d -> d.getTitle() != null && d.getTitle().contains("习题"))
                .map(Doc::getId)
                .collect(Collectors.toSet());
        List<Chunk> all = chunkRepository.findAll().stream()
                .filter(c -> approvedDocIds.contains(c.getDocId()))
                .collect(Collectors.toList());
        if (all.isEmpty()) {
            return new ArrayList<>();
        }
        List<Chunk> result = collect(all, queryText, exerciseDocIds, topK);
        // 核心名词没有命中任何切片时（例如问法用词与资料不同），退回纯词片匹配再试一次
        if (result.isEmpty() && !headOf(queryText).isEmpty()) {
            result = match(all, queryText, exerciseDocIds, false, topK);
        }
        return result;
    }

    private List<Chunk> collect(List<Chunk> all, String queryText, Set<Long> exerciseDocIds, int topK) {
        return match(all, queryText, exerciseDocIds, true, topK);
    }

    private List<Chunk> match(List<Chunk> all, String queryText, Set<Long> exerciseDocIds, boolean useHead, int topK) {
        Set<String> queryGrams = bigrams(stripStopWords(queryText));
        String head = useHead ? headOf(queryText).toLowerCase() : "";
        List<Scored> scored = new ArrayList<>();
        for (Chunk chunk : all) {
            String contentLower = chunk.getContent().toLowerCase();
            // 切片里常有“TCP 三次握手”这类被空格拆开的词，去掉空白后再切二元组，避免整词被割裂
            Set<String> chunkGrams = bigrams(chunk.getContent().replaceAll("\\s+", ""));
            // 提问的核心名词没有出现在切片里，说明不是同一话题，直接跳过
            if (!head.isEmpty() && !contentLower.contains(head)) {
                scored.add(new Scored(chunk, 0));
                continue;
            }
            int hit = 0;
            for (String g : queryGrams) {
                if (chunkGrams.contains(g)) {
                    hit++;
                }
            }
            // 提问词覆盖不足的切片直接判为无关，避免“只命中一个词”就召回别学科的片段
            if (queryGrams.size() >= 3 && (double) hit / queryGrams.size() < MIN_COVERAGE) {
                scored.add(new Scored(chunk, 0));
                continue;
            }
            double score = overlapScore(queryGrams, chunkGrams);
            // 习题集是练习材料，同样相关时让讲义、问答与大纲优先
            if (exerciseDocIds.contains(chunk.getDocId())) {
                score *= 0.85;
            }
            scored.add(new Scored(chunk, score));
        }
        scored.sort((a, b) -> Double.compare(b.score, a.score));

        // 相关性阈值：绝对下限 + 相对下限，避免把几乎不相关的切片也塞进答案
        double best = scored.isEmpty() ? 0 : scored.get(0).score;
        double threshold = Math.max(MIN_SCORE, best * RELATIVE_CUTOFF);

        List<Chunk> result = new ArrayList<>();
        for (Scored s : scored) {
            if (result.size() >= topK) {
                break;
            }
            if (s.score < threshold || s.score <= 0) {
                continue;
            }
            result.add(s.chunk);
        }
        return result;
    }

    /** 中文疑问词与虚词：检索前剔除，避免“什么/怎么/区别”这类词把无关切片也匹配上。 */
    private static final String[] STOP_WORDS = {
            "什么", "怎么", "怎样", "如何", "为什么", "哪些", "哪个", "哪里", "请问", "请",
            "一下", "可以", "能否", "是不是", "有没有", "以及",
            "的区别", "区别", "不同", "介绍", "讲讲", "说说", "简单", "主要", "一般",
            "通常", "需要", "应该", "多少", "几个", "有哪", "是什么", "是", "的", "了",
            "吗", "呢", "啊", "我", "你", "它", "这", "那", "帮", "给"
    };

    private String stripStopWords(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        String t = text;
        for (String w : STOP_WORDS) {
            t = t.replace(w, " ");
        }
        // 去掉空白与常见标点，只保留有效关键词
        String cleaned = t.replaceAll("[\\s，。？！、；：,.?!;:\"'（）()《》]+", "");
        return cleaned.isBlank() ? text.trim() : cleaned;
    }

    /** 命中的二元组数量占查询二元组数量的比例。 */
    private double overlapScore(Set<String> queryGrams, Set<String> chunkGrams) {
        if (queryGrams.isEmpty()) {
            return 0;
        }
        int hit = 0;
        for (String g : queryGrams) {
            if (chunkGrams.contains(g)) {
                hit++;
            }
        }
        return (double) hit / queryGrams.size();
    }

    /** 取提问的核心名词（去掉疑问词与虚词后的前两个字）。 */
    private String headOf(String queryText) {
        String q = stripStopWords(queryText);
        q = q.replaceAll("[\\s?？。，,；;:：！!、]", "");
        if (q.length() < 2) {
            return q;
        }
        return q.substring(0, 2);
    }

    private Set<String> bigrams(String text) {
        Set<String> grams = new HashSet<>();
        if (text == null || text.isBlank()) {
            return grams;
        }
        String t = text.trim();
        for (int i = 0; i < t.length() - 1; i++) {
            grams.add(t.substring(i, i + 2));
        }
        if (t.length() == 1) {
            grams.add(t);
        }
        return grams;
    }

    private static class Scored {
        final Chunk chunk;
        final double score;

        Scored(Chunk chunk, double score) {
            this.chunk = chunk;
            this.score = score;
        }
    }
}
