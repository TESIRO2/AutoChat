package com.autochat.tools.order;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyDescription;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

import java.util.Map;
import java.util.function.Function;

/**
 * 订单 MCP 工具
 */
@Slf4j
@Configuration
public class OrderTools {

    private final OrderApiClient orderApiClient;

    public OrderTools(OrderApiClient orderApiClient) {
        this.orderApiClient = orderApiClient;
    }

    public record OrderQueryRequest(
            @JsonProperty(required = false) @JsonPropertyDescription("订单编号，精确查询") String orderId,
            @JsonProperty(required = false) @JsonPropertyDescription("用户ID，查询该用户所有订单") String userId
    ) {}

    public record OrderRefundRequest(
            @JsonProperty(required = true) @JsonPropertyDescription("订单编号") String orderId,
            @JsonProperty(required = true) @JsonPropertyDescription("退款原因") String reason,
            @JsonProperty(required = false) @JsonPropertyDescription("退款金额，为空则全额退款") String amount
    ) {}

    public record LogisticsRequest(
            @JsonProperty(required = true) @JsonPropertyDescription("订单编号") String orderId
    ) {}

    @Bean
    @Description("查询订单信息")
    public Function<OrderQueryRequest, Map<String, Object>> orderQuery() {
        return request -> {
            log.info("调用 orderQuery: orderId={}, userId={}", request.orderId(), request.userId());
            return orderApiClient.queryOrder(request.orderId(), request.userId());
        };
    }

    @Bean
    @Description("发起退款申请")
    public Function<OrderRefundRequest, Map<String, Object>> orderRefund() {
        return request -> {
            log.info("调用 orderRefund: orderId={}, reason={}", request.orderId(), request.reason());
            return orderApiClient.createRefund(request.orderId(), request.reason(), request.amount());
        };
    }

    @Bean
    @Description("查询物流轨迹")
    public Function<LogisticsRequest, Map<String, Object>> logisticsTrack() {
        return request -> {
            log.info("调用 logisticsTrack: orderId={}", request.orderId());
            return orderApiClient.trackLogistics(request.orderId());
        };
    }
}
