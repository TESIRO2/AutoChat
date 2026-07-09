package com.autochat.memory.context;

import com.autochat.common.enums.MessageRole;
import com.autochat.common.model.ChatMessage;
import com.autochat.common.model.ConversationContext;
import com.autochat.common.model.IntentResult;
import com.autochat.common.model.Session;
import com.autochat.common.model.ToolCallRecord;
import com.autochat.common.store.SessionStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 会话上下文管理器 — 封装短期记忆的读写逻辑
 */
@Slf4j
@Service
public class SessionContextManager {

    private final SessionStore sessionStore;

    public SessionContextManager(SessionStore sessionStore) {
        this.sessionStore = sessionStore;
    }

    /**
     * 加载会话上下文（用于构建 LLM Prompt）
     */
    public ConversationContext loadContext(String sessionId, int recentLimit) {
        Session session = sessionStore.getSession(sessionId);
        List<ChatMessage> recentMessages = sessionStore.getRecentMessages(sessionId, recentLimit);

        log.debug("加载会话上下文: sessionId={}, messages={}", sessionId, recentMessages.size());

        return ConversationContext.builder()
                .sessionId(sessionId)
                .userId(session.getUserId())
                .channel(session.getChannel())
                .recentMessages(recentMessages)
                .metadata(session.getMetadata())
                .build();
    }

    /**
     * 保存一轮对话（用户消息 + Agent 回复）
     */
    public void saveTurn(String sessionId, String userMessage, String agentReply,
                         IntentResult intent, List<ToolCallRecord> toolCalls) {
        // 保存用户消息
        ChatMessage userMsg = ChatMessage.builder()
                .role(MessageRole.USER)
                .content(userMessage)
                .intent(intent != null ? intent.getIntent() : null)
                .entities(intent != null ? intent.getEntities() : null)
                .build();
        sessionStore.appendMessage(sessionId, userMsg);

        // 保存 Agent 回复
        ChatMessage agentMsg = ChatMessage.builder()
                .role(MessageRole.ASSISTANT)
                .content(agentReply)
                .toolCalls(toolCalls)
                .build();
        sessionStore.appendMessage(sessionId, agentMsg);

        log.debug("保存会话轮次: sessionId={}", sessionId);
    }
}
