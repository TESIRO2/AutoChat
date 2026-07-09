package com.autochat.common.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 会话上下文 — 用于构建 LLM Prompt
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ConversationContext {

    private String sessionId;
    private String userId;
    private String channel;
    private List<ChatMessage> recentMessages;
    private Map<String, Object> metadata;
}
