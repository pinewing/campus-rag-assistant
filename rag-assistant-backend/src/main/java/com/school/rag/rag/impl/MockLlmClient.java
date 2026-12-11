package com.school.rag.rag.impl;

import com.school.rag.model.Chunk;
import com.school.rag.rag.LlmClient;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 本地兜底大模型实现：资料召回 → 内置知识表 → 友好兜底。
 * 始终注册，作为远程大模型不可用或用户未确认调用时的本地兜底。
 */
@Component
public class MockLlmClient implements LlmClient {

    private final MockKnowledgeBase knowledgeBase;

    public MockLlmClient(MockKnowledgeBase knowledgeBase) {
        this.knowledgeBase = knowledgeBase;
    }

    @Override
    public String generate(String question, List<Chunk> contexts) {
        // 1. 资料有召回：基于课程资料拼装（RAG 主链路）
        if (contexts != null && !contexts.isEmpty()) {
            StringBuilder sb = new StringBuilder();
            sb.append("在课程资料中命中 ").append(contexts.size()).append(" 段相关内容（本地兜底模式，接入大模型后会整理成通顺讲解）：\n");
            for (int i = 0; i < contexts.size(); i++) {
                Chunk c = contexts.get(i);
                String content = bestSentences(question, c.getContent(), 2);
                sb.append(i + 1).append(". ").append(content).append("\n");
                sb.append("   出处：").append(locator(c)).append("\n");
            }
            return sb.toString();
        }

        // 2. 资料无召回：先查内置通用知识表
        return knowledgeBase.answer(question)
                .map(a -> "【内置知识 · 离线兜底】" + a)
                // 3. 内置表也未命中：友好兜底，不再阻断问答
                .orElse("当前课程资料与内置知识库中都没有直接对应的内容。本系统目前为演示骨架，接入真实大模型后即可针对任意问题直接作答；你可以换个更具体的问法，或上传相关课程资料后再提问。");
    }

    /** 从切片里挑出与提问最相关的若干句，而不是机械截前 120 字。 */
    private String bestSentences(String question, String content, int max) {
        String flat = content.replaceAll("\\s+", " ").trim();
        // 问答型切片本身就是「问 + 答 + 出处」，整段返回最完整，不再二次拆句
        if (flat.contains("问：") && flat.contains("答：")) {
            return clip(flat, 260);
        }
        String q = question == null ? "" : question.replaceAll("[\\s?？。，,；;:：！!]", "");
        String[] parts = content.split("(?<=[。！？])");
        List<String> picked = new ArrayList<>();
        List<Integer> pickedScore = new ArrayList<>();
        for (String raw : parts) {
            String s = raw.replaceAll("\\s+", " ").trim();
            if (s.length() < 6) {
                continue;
            }
            int score = overlap(s, q);
            if (picked.size() < max) {
                picked.add(s);
                pickedScore.add(score);
                continue;
            }
            int minIdx = 0;
            for (int i = 1; i < pickedScore.size(); i++) {
                if (pickedScore.get(i) < pickedScore.get(minIdx)) {
                    minIdx = i;
                }
            }
            if (score > pickedScore.get(minIdx)) {
                picked.set(minIdx, s);
                pickedScore.set(minIdx, score);
            }
        }
        // 按得分从高到低拼接，保留原始语序感
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < picked.size(); i++) {
            order.add(i);
        }
        order.sort((a, b) -> pickedScore.get(b) - pickedScore.get(a));
        StringBuilder sb = new StringBuilder();
        for (int idx : order) {
            if (sb.length() > 0) {
                sb.append(" ");
            }
            String s = picked.get(idx);
            sb.append(clip(s, 200));
        }
        return sb.length() == 0 ? content.replaceAll("\\s+", " ").trim() : sb.toString();
    }

    /** 超长句子按逗号/分号就近截断，保留完整语义单元，避免在词中间断开。 */
    private String clip(String s, int limit) {
        if (s.length() <= limit) {
            return s;
        }
        int cut = -1;
        for (int i = limit; i > limit / 2; i--) {
            char c = s.charAt(i);
            if (c == '，' || c == '；' || c == '、' || c == '。') {
                cut = i;
                break;
            }
        }
        if (cut <= 0) {
            cut = limit;
        }
        return s.substring(0, cut + 1).trim();
    }

    /** 句子与提问的二元词重合数。 */
    private int overlap(String sentence, String key) {
        int hit = 0;
        for (int i = 0; i + 2 <= key.length(); i++) {
            if (sentence.contains(key.substring(i, i + 2))) {
                hit++;
            }
        }
        return hit;
    }

    /** 出处文本：“操作系统 · 四、死锁 · 第 96-118 行”。 */
    private String locator(Chunk c) {
        StringBuilder sb = new StringBuilder();
        sb.append(c.getDocTitle() == null ? "课程资料" : c.getDocTitle());
        if (c.getSection() != null && !c.getSection().isBlank()) {
            sb.append(" · ").append(c.getSection());
        }
        if (c.getLineStart() != null) {
            sb.append(" · 第 ").append(c.getLineStart());
            if (c.getLineEnd() != null && !c.getLineEnd().equals(c.getLineStart())) {
                sb.append("-").append(c.getLineEnd());
            }
            sb.append(" 行");
        }
        return sb.toString();
    }
}
