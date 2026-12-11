package com.school.rag.chat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.rag.common.BusinessException;
import com.school.rag.model.Chunk;
import com.school.rag.model.QaRecord;
import com.school.rag.rag.EmbeddingClient;
import com.school.rag.rag.LlmClient;
import com.school.rag.rag.VectorStore;
import com.school.rag.rag.impl.MockLlmClient;
import com.school.rag.rag.impl.RemoteLlmClient;
import com.school.rag.repository.DocRepository;
import com.school.rag.repository.QaRecordRepository;
import org.springframework.beans.factory.ObjectProvider;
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
    private final MockLlmClient fallbackLlm;
    private final ObjectProvider<RemoteLlmClient> remoteLlmProvider;
    private final QaRecordRepository qaRecordRepository;
    private final DocRepository docRepository;
    private final ObjectMapper objectMapper;

    @Value("${rag.top-k:3}")
    private int topK;

    public ChatService(EmbeddingClient embeddingClient,
                       VectorStore vectorStore,
                       MockLlmClient fallbackLlm,
                       ObjectProvider<RemoteLlmClient> remoteLlmProvider,
                       QaRecordRepository qaRecordRepository,
                       DocRepository docRepository,
                       ObjectMapper objectMapper) {
        this.embeddingClient = embeddingClient;
        this.vectorStore = vectorStore;
        this.fallbackLlm = fallbackLlm;
        this.remoteLlmProvider = remoteLlmProvider;
        this.qaRecordRepository = qaRecordRepository;
        this.docRepository = docRepository;
        this.objectMapper = objectMapper;
    }

    /** RAG 在线问答：向量化 → 检索召回 → 生成答案 → 记录历史。 */
    public Map<String, Object> ask(Long userId, String question, boolean useRemoteLlm) {
        if (question == null || question.isBlank()) {
            throw new BusinessException("问题不能为空");
        }
        float[] queryEmbedding = embeddingClient.embed(question);
        List<Chunk> contexts = vectorStore.search(queryEmbedding, question, topK);

        // 补上资料标题，便于答案与来源标注“哪份资料 · 哪一节 · 第几行”
        for (Chunk c : contexts) {
            docRepository.findById(c.getDocId()).ifPresent(doc -> c.setDocTitle(doc.getTitle()));
        }

        LlmClient llm = chooseLlm(useRemoteLlm);
        String answer = llm.generate(question, contexts);

        List<Map<String, Object>> sources = new ArrayList<>();
        for (Chunk c : contexts) {
            Map<String, Object> source = new HashMap<>();
            source.put("chunkId", c.getId());
            source.put("docId", c.getDocId());
            source.put("chunkIndex", c.getChunkIndex());
            source.put("content", c.getContent());
            source.put("title", c.getDocTitle());
            source.put("section", c.getSection());
            source.put("lineStart", c.getLineStart());
            source.put("lineEnd", c.getLineEnd());
            source.put("locator", locator(c));
            sources.add(source);
        }

        QaRecord record = new QaRecord();
        record.setUserId(userId);
        record.setQuestion(question);
        record.setAnswer(answer);
        record.setSources(toJson(sources));
        // 一次插入并取回 id，前端据此对这条回答打分或转人工
        Long qaId = qaRecordRepository.saveReturningId(record);
        Map<String, Object> result = new HashMap<>();
        result.put("qaId", qaId);
        result.put("answer", answer);
        result.put("sources", sources);
        return result;
    }

    /** 学生对回答进行评价：1 有用，-1 没用，可附原因。 */
    public void feedback(Long userId, Long qaId, int rating, String comment) {
        if (!qaRecordRepository.updateFeedback(qaId, userId, rating, comment)) {
            throw new BusinessException("记录不存在或不属于当前账号");
        }
    }

    /** 学生点“转人工”：标记该条回答需要老师接手。 */
    public void handoff(Long userId, Long qaId, String reason) {
        if (!qaRecordRepository.markHandoff(qaId, userId, reason)) {
            throw new BusinessException("记录不存在或不属于当前账号");
        }
    }

    public List<QaRecord> history(Long userId) {
        return qaRecordRepository.findByUserId(userId);
    }

    /** 来源列表按 JSON 存库，导出日志时能直接解析出出处。 */
    private String toJson(List<Map<String, Object>> sources) {
        try {
            return objectMapper.writeValueAsString(sources);
        } catch (Exception e) {
            return "[]";
        }
    }

    /** 出处文本：“操作系统 · 四、死锁 · 第 96-118 行”。 */
    private String locator(Chunk c) {
        StringBuilder sb = new StringBuilder();
        sb.append(c.getDocTitle() == null ? "未知资料" : c.getDocTitle());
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

    /** 选择生成器：用户确认调用远程模型且远程客户端可用时走远程，否则本地兜底。 */
    private LlmClient chooseLlm(boolean useRemoteLlm) {
        if (useRemoteLlm) {
            RemoteLlmClient remote = remoteLlmProvider.getIfAvailable();
            if (remote != null) {
                return remote;
            }
        }
        return fallbackLlm;
    }
}
