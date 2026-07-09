package com.autochat.common.store;

import com.autochat.common.enums.SessionStatus;
import com.autochat.common.model.ChatMessage;
import com.autochat.common.model.Session;

import java.util.List;
import java.util.Map;

/**
 * 会话存储抽象 — 由外部实现（MySQL+Redis / MongoDB / 内存等）
 */
public interface SessionStore {

    Session createSession(String userId, String channel, Map<String, Object> metadata);
    Session getSession(String sessionId);
    void updateSessionStatus(String sessionId, SessionStatus status);
    void appendMessage(String sessionId, ChatMessage message);
    List<ChatMessage> getRecentMessages(String sessionId, int limit);
    List<ChatMessage> searchMessages(String sessionId, String keyword, int limit);
}
