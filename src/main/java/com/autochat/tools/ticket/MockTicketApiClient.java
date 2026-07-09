package com.autochat.tools.ticket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mock 工单 API — 开发/测试用
 */
@Slf4j
@Component
@ConditionalOnMissingBean(TicketApiClient.class)
public class MockTicketApiClient implements TicketApiClient {

    @Override
    public Map<String, Object> create(String userId, String category, String description, String orderId, String priority) {
        log.debug("Mock ticketCreate: userId={}, category={}", userId, category);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ticket_id", "TK" + System.currentTimeMillis());
        result.put("status", "open");
        result.put("category", category);
        result.put("message", "工单已创建，我们会尽快处理");
        return result;
    }

    @Override
    public List<Map<String, Object>> query(String ticketId, String userId, String status) {
        log.debug("Mock ticketQuery: ticketId={}, userId={}", ticketId, userId);
        Map<String, Object> ticket = new LinkedHashMap<>();
        ticket.put("ticket_id", ticketId != null ? ticketId : "TK001");
        ticket.put("status", "processing");
        ticket.put("category", "物流问题");
        ticket.put("description", "快递迟迟未到");
        ticket.put("created_at", "2026-07-09 10:00:00");
        return List.of(ticket);
    }

    @Override
    public Map<String, Object> update(String ticketId, String status, String addComment, String assignee) {
        log.debug("Mock ticketUpdate: ticketId={}", ticketId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ticket_id", ticketId);
        result.put("status", status != null ? status : "processing");
        result.put("message", "工单已更新");
        return result;
    }

    @Override
    public Map<String, Object> close(String ticketId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("ticket_id", ticketId);
        result.put("status", "closed");
        return result;
    }
}
