package com.school.rag.rag;

/**
 * 文本向量化接口。
 * 真实实现可接入 OpenAI/通义/智谱 Embedding 模型或本地 bge 模型；
 * 当前核心版使用 Mock 实现占位，接口签名保持不变。
 */
public interface EmbeddingClient {

    /** 将文本转换为固定维度的向量。 */
    float[] embed(String text);

    /** 向量维度，Mock 与真实实现需保持一致。 */
    int dimension();
}
