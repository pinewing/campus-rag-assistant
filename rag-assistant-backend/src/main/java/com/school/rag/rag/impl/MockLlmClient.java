package com.school.rag.rag.impl;

import com.school.rag.model.Chunk;
import com.school.rag.rag.LlmClient;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Mock 大模型生成实现：基于召回片段拼装占位答案。
 * 接入真实大模型时，替换本类的 generate 方法即可，输入输出契约不变。
 */
@Component
public class MockLlmClient implements LlmClient {

    @Override
    public String generate(String question, List<Chunk> contexts) {
        if (contexts == null || contexts.isEmpty()) {
            return "未在已上传资料中检索到相关内容，请先上传课程资料，或换个说法提问。";
        }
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
}
