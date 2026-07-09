package com.autochat.common.store;

import com.autochat.common.enums.SessionStatus;
import com.autochat.common.model.ChatMessage;
import com.autochat.common.model.Session;
import com.autochat.common.util.IdGenerator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * 内存版 SessionStore — 开发/测试用，生产环境替换为 MySQL+Redis 实现
 */
@Slf4j
@Component
@ConditionalOnMissingBean(SessionStore.class)
public class InMemorySessionStore implements SessionStore {

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private final Map<String, List<ChatMessage>> messages = new ConcurrentHashMap<>();

    @Override
    public Session createSession(String userId, String channel, Map<String, Object> metadata) {
        String id = IdGenerator.standardUuid();
        Session session = Session.builder()
                .id(id).userId(userId).channel(channel)
                .status(SessionStatus.ACTIVE).metadata(metadata)
                .createdAt(LocalDateTime.now()).updatedAt(LocalDateTime.now())
                .build();
        sessions.put(id, session);
        messages.put(id, new CopyOnWriteArrayList<>());
        log.debug("创建会话: id={}, userId={}", id, userId);
        return session;
    }

    @Override
    public Session getSession(String sessionId) {
        Session session = sessions.get(sessionId);
        if (session == null) {
            // 自动创建会话（开发便利）
            return createSession("anonymous", "web", Map.of());
        }
        return session;
    }

    @Override
    public void updateSessionStatus(String sessionId, SessionStatus status) {
        Session session = sessions.get(sessionId);
        if (session != null) {
            session.setStatus(status);
            session.setUpdatedAt(LocalDateTime.now());
        }
    }

    @Override
    public void appendMessage(String sessionId, ChatMessage message) {
        messages.computeIfAbsent(sessionId, k -> new CopyOnWriteArrayList<>()).add(message);
    }

    @Override
    public List<ChatMessage> getRecentMessages(String sessionId, int limit) {
        List<ChatMessage> list = messages.getOrDefault(sessionId, List.of());
        int from = Math.max(0, list.size() - limit);
        return new ArrayList<>(list.subList(from, list.size()));
    }

    @Override
    public List<ChatMessage> searchMessages(String sessionId, String keyword, int limit) {
        return messages.getOrDefault(sessionId, List.of()).stream()
                .filter(m -> m.getContent() != null && m.getContent().contains(keyword))
                .limit(limit)
                .collect(Collectors.toList());
    }
}
