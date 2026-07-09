package com.autochat.agent.llm;

import com.autochat.common.model.ChatMessage;
import com.autochat.common.model.IntentResult;
import com.autochat.common.enums.MessageRole;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * LLM 客户端实现 — 基于 Spring AI ChatModel
 */
@Slf4j
@Service
public class ClaudeClient implements LlmClient {

    private final ChatModel chatModel;

    public ClaudeClient(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public String chat(String prompt) {
        return chatModel.call(new Prompt(new UserMessage(prompt)))
                .getResult().getOutput().getText();
    }

    @Override
    public String chat(String systemPrompt, String userMessage) {
        List<Message> messages = List.of(
                new SystemMessage(systemPrompt),
                new UserMessage(userMessage)
        );
        return chatModel.call(new Prompt(messages)).getResult().getOutput().getText();
    }

    @Override
    public String chat(List<ChatMessage> chatMessages) {
        List<Message> messages = chatMessages.stream()
                .map(this::toSpringAiMessage)
                .collect(Collectors.toList());
        return chatModel.call(new Prompt(messages)).getResult().getOutput().getText();
    }

    @Override
    public IntentResult classify(String message, List<ChatMessage> context, List<ToolDefinition> tools) {
        // 构建分类 prompt
        StringBuilder sb = new StringBuilder();
        sb.append("请分析以下用户消息的意图，返回 JSON 格式：\n");
        sb.append("{\"intent\":\"意图编码\",\"confidence\":0.95,\"entities\":{}}\n\n");
        sb.append("可选意图：");
        sb.append("ORDER_QUERY, ORDER_REFUND, TICKET_CREATE, TICKET_QUERY, ");
        sb.append("PRODUCT_CONSULT, FAQ, COMPLAINT, CHITCHAT, UNKNOWN\n\n");
        sb.append("用户消息：").append(message);

        String result = chat(sb.toString());
        log.debug("意图分类结果: {}", result);

        // 简单解析 JSON 结果
        try {
            String json = extractJson(result);
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            return mapper.readValue(json, IntentResult.class);
        } catch (Exception e) {
            log.warn("意图分类结果解析失败，返回 UNKNOWN: {}", e.getMessage());
            return IntentResult.builder()
                    .intent("UNKNOWN").confidence(0.0).rawText(message).build();
        }
    }

    private Message toSpringAiMessage(ChatMessage msg) {
        return switch (msg.getRole()) {
            case SYSTEM -> new SystemMessage(msg.getContent());
            case USER -> new UserMessage(msg.getContent());
            case ASSISTANT -> new AssistantMessage(msg.getContent());
            case TOOL -> new AssistantMessage(msg.getContent());
        };
    }

    private String extractJson(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }
}
