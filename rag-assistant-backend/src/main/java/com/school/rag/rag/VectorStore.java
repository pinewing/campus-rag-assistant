package com.school.rag.rag;

import com.school.rag.model.Chunk;

import java.util.List;

/**
 * 向量检索接口。
 * 真实实现可接入 Milvus/Chroma/pgvector，按向量余弦相似度召回；
 * 当前 Mock 实现基于关键词重合度打分，流程与真实链路一致。
 */
public interface VectorStore {

    /** 检索与查询最相关的若干切片。 */
    List<Chunk> search(float[] queryEmbedding, String queryText, int topK);
}
