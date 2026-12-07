package com.school.rag.chat;

import com.school.rag.common.BusinessException;
import com.school.rag.model.Chunk;
import com.school.rag.model.Doc;
import com.school.rag.model.QaRecord;
import com.school.rag.rag.EmbeddingClient;
import com.school.rag.rag.LlmClient;
import com.school.rag.rag.VectorStore;
import com.school.rag.repository.DocRepository;
import com.school.rag.repository.QaRecordRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class ChatService {

    private final EmbeddingClient embeddingClient;
    private final VectorStore vectorStore;
    private final LlmClient llmClient;
    private final QaRecordRepository qaRecordRepository;
    private final DocRepository docRepository;

    @Value("${rag.top-k:3}")
    private int topK;

    public ChatService(EmbeddingClient embeddingClient,
                       VectorStore vectorStore,
                       LlmClient llmClient,
                       QaRecordRepository qaRecordRepository,
                       DocRepository docRepository) {
        this.embeddingClient = embeddingClient;
        this.vectorStore = vectorStore;
        this.llmClient = llmClient;
        this.qaRecordRepository = qaRecordRepository;
        this.docRepository = docRepository;
    }

    /** RAG 在线问答：向量化 → 检索召回 → 生成答案 → 记录历史。 */
    public Map<String, Object> ask(Long userId, String question) {
        if (question == null || question.isBlank()) {
            throw new BusinessException("问题不能为空");
        }
        float[] queryEmbedding = embeddingClient.embed(question);
        List<Chunk> contexts = vectorStore.search(queryEmbedding, question, topK);
        String answer = llmClient.generate(question, contexts);

        List<Map<String, Object>> sources = new ArrayList<>();
        for (Chunk c : contexts) {
            Map<String, Object> source = new HashMap<>();
            source.put("chunkId", c.getId());
            source.put("docId", c.getDocId());
            source.put("chunkIndex", c.getChunkIndex());
            source.put("content", c.getContent());
            docRepository.findById(c.getDocId()).ifPresent(doc -> source.put("title", doc.getTitle()));
            sources.add(source);
        }

        QaRecord record = new QaRecord();
        record.setUserId(userId);
        record.setQuestion(question);
        record.setAnswer(answer);
        record.setSources(sources.toString());
        qaRecordRepository.save(record);

        Map<String, Object> result = new HashMap<>();
        result.put("answer", answer);
        result.put("sources", sources);
        return result;
    }

    public List<QaRecord> history(Long userId) {
        return qaRecordRepository.findByUserId(userId);
    }
}
