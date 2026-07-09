package com.autochat.tools.ticket;

import java.util.List;
import java.util.Map;

/**
 * 工单服务 API 客户端抽象 — 由外部实现
 */
public interface TicketApiClient {

    Map<String, Object> create(String userId, String category, String description, String orderId, String priority);
    List<Map<String, Object>> query(String ticketId, String userId, String status);
    Map<String, Object> update(String ticketId, String status, String addComment, String assignee);
    Map<String, Object> close(String ticketId);
}
