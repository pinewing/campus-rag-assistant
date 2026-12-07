package com.school.rag.rag.impl;

import com.school.rag.model.Chunk;
import com.school.rag.repository.ChunkRepository;
import com.school.rag.rag.VectorStore;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Mock 检索实现：基于字符二元组重合度召回，模拟向量相似度排序。
 * 流程与真实向量库一致：取出候选切片 → 打分排序 → 返回 TopK。
 */
@Component
public class MockVectorStore implements VectorStore {

    private final ChunkRepository chunkRepository;

    public MockVectorStore(ChunkRepository chunkRepository) {
        this.chunkRepository = chunkRepository;
    }

    @Override
    public List<Chunk> search(float[] queryEmbedding, String queryText, int topK) {
        List<Chunk> all = chunkRepository.findAll();
        if (all.isEmpty()) {
            return new ArrayList<>();
        }
        Set<String> queryGrams = bigrams(queryText);
        List<Scored> scored = new ArrayList<>();
        for (Chunk chunk : all) {
            double score = overlapScore(queryGrams, bigrams(chunk.getContent()));
            scored.add(new Scored(chunk, score));
        }
        scored.sort((a, b) -> Double.compare(b.score, a.score));

        List<Chunk> result = new ArrayList<>();
        for (int i = 0; i < Math.min(topK, scored.size()); i++) {
            result.add(scored.get(i).chunk);
        }
        return result;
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
