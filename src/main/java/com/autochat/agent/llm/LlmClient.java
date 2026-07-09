package com.autochat.agent.llm;

import com.autochat.common.model.ChatMessage;
import com.autochat.common.model.IntentResult;

import java.util.List;

/**
 * LLM 客户端抽象 — 支持多模型切换
 */
public interface LlmClient {

    /** 普通对话 */
    String chat(String prompt);

    /** 带系统提示的对话 */
    String chat(String systemPrompt, String userMessage);

    /** 多轮对话 */
    String chat(List<ChatMessage> messages);

    /**
     * Function Calling — 意图分类
     */
    IntentResult classify(String message, List<ChatMessage> context, List<ToolDefinition> tools);

    // ========== 内部类型 ==========

    record ToolDefinition(String name, String description, String parametersJson) {}
}
