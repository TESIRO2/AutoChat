package com.autochat.common.model;

import com.autochat.common.enums.MessageRole;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 聊天消息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChatMessage {

    private Long id;
    private String sessionId;
    private MessageRole role;
    private String content;

    /** 识别的意图 */
    private String intent;

    /** 提取的实体 */
    private Map<String, String> entities;

    /** 工具调用记录 */
    private List<ToolCallRecord> toolCalls;

    private LocalDateTime createdAt;

    // ========== 便捷工厂方法 ==========

    public static ChatMessage system(String content) {
        return ChatMessage.builder().role(MessageRole.SYSTEM).content(content).build();
    }

    public static ChatMessage user(String content) {
        return ChatMessage.builder().role(MessageRole.USER).content(content).build();
    }

    public static ChatMessage assistant(String content) {
        return ChatMessage.builder().role(MessageRole.ASSISTANT).content(content).build();
    }

    public static ChatMessage tool(String content, List<ToolCallRecord> toolCalls) {
        return ChatMessage.builder().role(MessageRole.TOOL).content(content).toolCalls(toolCalls).build();
    }
}
