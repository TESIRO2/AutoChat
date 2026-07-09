package com.autochat.tools.ticket;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 工单 MCP 工具
 */
@Slf4j
@Configuration
public class TicketTools {

    private final TicketApiClient ticketApiClient;

    public TicketTools(TicketApiClient ticketApiClient) {
        this.ticketApiClient = ticketApiClient;
    }

    public record TicketCreateRequest(
            @JsonProperty(required = true) @JsonPropertyDescription("用户ID") String userId,
            @JsonProperty(required = true) @JsonPropertyDescription("工单分类") String category,
            @JsonProperty(required = true) @JsonPropertyDescription("问题描述") String description,
            @JsonProperty(required = false) @JsonPropertyDescription("关联订单号") String orderId,
            @JsonProperty(required = false) @JsonPropertyDescription("优先级: low/normal/high/urgent") String priority
    ) {}

    public record TicketQueryRequest(
            @JsonProperty(required = false) @JsonPropertyDescription("工单ID") String ticketId,
            @JsonProperty(required = false) @JsonPropertyDescription("用户ID") String userId,
            @JsonProperty(required = false) @JsonPropertyDescription("工单状态") String status
    ) {}

    public record TicketUpdateRequest(
            @JsonProperty(required = true) @JsonPropertyDescription("工单ID") String ticketId,
            @JsonProperty(required = false) @JsonPropertyDescription("新状态") String status,
            @JsonProperty(required = false) @JsonPropertyDescription("添加备注") String addComment,
            @JsonProperty(required = false) @JsonPropertyDescription("指派人") String assignee
    ) {}

    @Bean
    @Description("创建工单")
    public Function<TicketCreateRequest, Map<String, Object>> ticketCreate() {
        return request -> {
            log.info("调用 ticketCreate: userId={}, category={}", request.userId(), request.category());
            return ticketApiClient.create(request.userId(), request.category(),
                    request.description(), request.orderId(), request.priority());
        };
    }

    @Bean
    @Description("查询工单")
    public Function<TicketQueryRequest, List<Map<String, Object>>> ticketQuery() {
        return request -> {
            log.info("调用 ticketQuery: ticketId={}, userId={}", request.ticketId(), request.userId());
            return ticketApiClient.query(request.ticketId(), request.userId(), request.status());
        };
    }

    @Bean
    @Description("更新工单")
    public Function<TicketUpdateRequest, Map<String, Object>> ticketUpdate() {
        return request -> {
            log.info("调用 ticketUpdate: ticketId={}", request.ticketId());
            return ticketApiClient.update(request.ticketId(), request.status(),
                    request.addComment(), request.assignee());
        };
    }
}
