package com.school.rag.rag.impl;

import com.school.rag.rag.EmbeddingClient;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Mock 向量化实现：基于文本哈希生成固定维度向量，仅用于骨架演示。
 * 接入真实 Embedding 模型时，替换本类实现即可，上层调用无需改动。
 */
@Component
public class MockEmbeddingClient implements EmbeddingClient {

    private static final int DIM = 64;

    @Override
    public int dimension() {
        return DIM;
    }

    @Override
    public float[] embed(String text) {
        float[] vec = new float[DIM];
        if (text == null || text.isBlank()) {
            return vec;
        }
        String t = text.trim();
        for (int i = 0; i < t.length(); i++) {
            hashPut(vec, String.valueOf(t.charAt(i)));
            if (i + 1 < t.length()) {
                hashPut(vec, t.substring(i, i + 2));
            }
        }
        // L2 归一化
        double norm = 0;
        for (float v : vec) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < DIM; i++) {
                vec[i] = (float) (vec[i] / norm);
            }
        }
        return vec;
    }

    private void hashPut(float[] vec, String token) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(token.getBytes(StandardCharsets.UTF_8));
            int bucket = Math.abs((digest[0] << 8 | digest[1])) % DIM;
            vec[bucket] += 1f;
        } catch (NoSuchAlgorithmException e) {
            vec[token.hashCode() & (DIM - 1)] += 1f;
        }
    }
}
