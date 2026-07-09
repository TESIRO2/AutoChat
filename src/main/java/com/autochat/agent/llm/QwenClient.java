package com.autochat.agent.llm;

import com.autochat.common.model.ChatMessage;
import com.autochat.common.model.IntentResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 通义千问 LLM 客户端实现
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "autochat.llm.provider", havingValue = "qwen")
public class QwenClient implements LlmClient {

    private final WebClient webClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${autochat.llm.qwen.api-key}")
    private String apiKey;

    @Value("${autochat.llm.qwen.base-url:https://dashscope.aliyuncs.com}")
    private String baseUrl;

    @Value("${autochat.llm.qwen.model:qwen-turbo}")
    private String model;

    public QwenClient(WebClient.Builder builder) {
        this.webClient = builder.build();
    }

    @Override
    public String chat(String prompt) {
        return chat(List.of(ChatMessage.user(prompt)));
    }

    @Override
    public String chat(String systemPrompt, String userMessage) {
        return chat(List.of(ChatMessage.system(systemPrompt), ChatMessage.user(userMessage)));
    }

    @Override
    public String chat(List<ChatMessage> messages) {
        try {
            List<Map<String, String>> apiMessages = messages.stream()
                    .map(m -> Map.of("role", m.getRole().getCode().toLowerCase(), "content", m.getContent()))
                    .collect(Collectors.toList());

            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", apiMessages,
                    "temperature", 0.7,
                    "max_tokens", 2048
            );

            String response = webClient.post()
                    .uri(baseUrl + "/compatible-mode/v1/chat/completions")
                    .header("Authorization", "Bearer " + apiKey)
                    .bodyValue(body)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            // 解析响应
            Map<String, Object> result = objectMapper.readValue(response, Map.class);
            List<Map<String, Object>> choices = (List<Map<String, Object>>) result.get("choices");
            Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
            return (String) message.get("content");
        } catch (Exception e) {
            log.error("通义千问调用失败: {}", e.getMessage(), e);
            throw new RuntimeException("LLM 调用失败", e);
        }
    }

    @Override
    public IntentResult classify(String message, List<ChatMessage> context, List<ToolDefinition> tools) {
        StringBuilder sb = new StringBuilder();
        sb.append("请分析以下用户消息的意图，返回 JSON 格式：\n");
        sb.append("{\"intent\":\"意图编码\",\"confidence\":0.95,\"entities\":{}}\n\n");
        sb.append("可选意图：ORDER_QUERY, ORDER_REFUND, TICKET_CREATE, TICKET_QUERY, ");
        sb.append("PRODUCT_CONSULT, FAQ, COMPLAINT, CHITCHAT, UNKNOWN\n\n");
        sb.append("用户消息：").append(message);

        String result = chat(sb.toString());
        log.debug("意图分类结果: {}", result);

        try {
            String json = extractJson(result);
            return objectMapper.readValue(json, IntentResult.class);
        } catch (Exception e) {
            log.warn("意图分类结果解析失败，返回 UNKNOWN: {}", e.getMessage());
            return IntentResult.builder().intent("UNKNOWN").confidence(0.0).rawText(message).build();
        }
    }

    private String extractJson(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) return text.substring(start, end + 1);
        return text;
    }
}
