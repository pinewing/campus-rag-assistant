package com.school.rag.rag;

import com.school.rag.model.Chunk;

import java.util.List;

/**
 * 大模型生成接口。
 * 真实实现可接入 DeepSeek/通义/智谱/Moonshot 等大模型 API；
 * 当前 Mock 实现基于召回片段拼装占位答案，预留接入点。
 */
public interface LlmClient {

    /** 根据问题与召回的上下文片段生成答案。 */
    String generate(String question, List<Chunk> contexts);
}
