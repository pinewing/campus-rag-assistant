package com.school.rag.rag.impl;

import com.school.rag.model.Chunk;
import com.school.rag.rag.LlmClient;
import org.springframework.stereotype.Component;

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
            sb.append("【Mock 回答：接入真实大模型后，将基于下列资料生成自然语言答案】\n\n");
            sb.append("问题：").append(question).append("\n\n");
            sb.append("检索到 ").append(contexts.size()).append(" 段相关资料：\n");
            for (int i = 0; i < contexts.size(); i++) {
                Chunk c = contexts.get(i);
                String content = c.getContent().replaceAll("\\s+", " ").trim();
                if (content.length() > 120) {
                    content = content.substring(0, 120) + "…";
                }
                sb.append(i + 1).append(". ").append(content).append("\n");
            }
            return sb.toString();
        }

        // 2. 资料无召回：先查内置通用知识表
        return knowledgeBase.answer(question)
                .map(a -> "【内置知识 · 离线兜底】" + a)
                // 3. 内置表也未命中：友好兜底，不再阻断问答
                .orElse("当前课程资料与内置知识库中都没有直接对应的内容。本系统目前为演示骨架，接入真实大模型后即可针对任意问题直接作答；你可以换个更具体的问法，或上传相关课程资料后再提问。");
    }
}
