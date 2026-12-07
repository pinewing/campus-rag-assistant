package com.school.rag.rag.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.school.rag.model.Chunk;
import com.school.rag.rag.LlmClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 远程大模型客户端（OpenAI 兼容 Chat Completions 协议）。
 * 当配置 llm.enabled=true 时接管生成；支持 DeepSeek / 通义百炼 / 智谱 / Moonshot 等
 * 提供 OpenAI 兼容接口的服务。调用失败时降级为提示文案，不中断问答链路。
 *
 * 密钥通过环境变量 LLM_API_KEY 注入，不写入仓库。
 */
@Component
@ConditionalOnProperty(name = "llm.enabled", havingValue = "true")
public class RemoteLlmClient implements LlmClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Value("${llm.base-url:https://api.deepseek.com/v1}")
    private String baseUrl;

    @Value("${llm.api-key:}")
    private String apiKey;

    @Value("${llm.model:deepseek-chat}")
    private String model;

    @Value("${llm.temperature:0.7}")
    private double temperature;

    @Value("${llm.timeout-seconds:30}")
    private int timeoutSeconds;

    /** 远程熔断标志：一旦判定余额/额度不足或鉴权失败，后续不再发起远程调用。 */
    private volatile boolean remoteDisabled = false;

    @Override
    public String generate(String question, List<Chunk> contexts) {
        if (remoteDisabled) {
            return "远程大模型暂不可用（余额/额度不足或已停用），本次已切换为本地兜底回答。";
        }

        String contextText = buildContext(contexts);
        String userContent = contextText.isEmpty()
                ? "问题：" + question
                : "问题：" + question + "\n\n参考资料：\n" + contextText;

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system",
                "content", "你是一名校园课程 AI 助教，回答准确、条理清晰、语言简洁。若提供了参考资料，优先依据资料作答；资料不足时可结合通用知识补充，但不要编造资料中没有的结论。"));
        messages.add(Map.of("role", "user", "content", userContent));

        Map<String, Object> body = new HashMap<>();
        body.put("model", model);
        body.put("temperature", temperature);
        body.put("messages", messages);

        try {
            String reqJson = MAPPER.writeValueAsString(body);
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .POST(HttpRequest.BodyPublishers.ofString(reqJson))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return extractContent(resp.body());
            }
            String respBody = resp.body() == null ? "" : resp.body();
            if (isBalanceOrAuthError(resp.statusCode(), respBody)) {
                remoteDisabled = true;
                return "远程大模型余额/额度不足或鉴权失败，已停用远程调用并切换本地兜底，不再继续扣费。";
            }
            return "远程大模型返回异常（HTTP " + resp.statusCode() + "），请稍后再试或检查模型配置。";
        } catch (Exception e) {
            return "调用大模型失败：" + e.getMessage() + "。请检查网络与 API Key 配置。";
        }
    }

    /** 识别余额/额度不足、欠费或鉴权类不可恢复错误。 */
    private boolean isBalanceOrAuthError(int status, String body) {
        if (status == 401 || status == 402 || status == 403 || status == 429) {
            return true;
        }
        String lower = body == null ? "" : body.toLowerCase();
        return lower.contains("insufficient balance") || lower.contains("余额不足")
                || lower.contains("额度") || lower.contains("quota") || lower.contains("balance");
    }

    private String buildContext(List<Chunk> contexts) {
        if (contexts == null || contexts.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < contexts.size(); i++) {
            String content = contexts.get(i).getContent().replaceAll("\\s+", " ").trim();
            sb.append(i + 1).append(". ").append(content).append("\n");
        }
        return sb.toString();
    }

    @SuppressWarnings("unchecked")
    private String extractContent(String respBody) throws Exception {
        Map<String, Object> root = MAPPER.readValue(respBody, Map.class);
        List<Map<String, Object>> choices = (List<Map<String, Object>>) root.get("choices");
        if (choices == null || choices.isEmpty()) {
            return "（模型未返回内容）";
        }
        Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
        Object content = message == null ? null : message.get("content");
        return content == null ? "（模型未返回内容）" : content.toString();
    }
}
