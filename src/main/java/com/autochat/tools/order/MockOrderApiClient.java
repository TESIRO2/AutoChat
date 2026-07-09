package com.autochat.tools.order;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mock 订单 API — 开发/测试用
 */
@Slf4j
@Component
@ConditionalOnMissingBean(OrderApiClient.class)
public class MockOrderApiClient implements OrderApiClient {

    @Override
    public Map<String, Object> queryOrder(String orderId, String userId) {
        log.debug("Mock queryOrder: orderId={}, userId={}", orderId, userId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", orderId != null ? orderId : "ORD20260709001");
        result.put("status", "paid");
        result.put("pay_time", "2026-07-08 14:30:00");
        result.put("estimated_ship", "2026-07-10");
        result.put("total_amount", "299.00");
        result.put("items", List.of(Map.of("name", "纯棉T恤 白色 XL", "quantity", 1, "price", "299.00")));
        return result;
    }

    @Override
    public Map<String, Object> getOrderDetail(String orderId) {
        return queryOrder(orderId, null);
    }

    @Override
    public Map<String, Object> createRefund(String orderId, String reason, String amount) {
        log.debug("Mock createRefund: orderId={}, reason={}", orderId, reason);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("refund_id", "REF" + System.currentTimeMillis());
        result.put("order_id", orderId);
        result.put("status", "pending");
        result.put("reason", reason);
        result.put("amount", amount != null ? amount : "299.00");
        result.put("message", "退款申请已提交，预计1-3个工作日内处理");
        return result;
    }

    @Override
    public Map<String, Object> trackLogistics(String orderId) {
        log.debug("Mock trackLogistics: orderId={}", orderId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("order_id", orderId != null ? orderId : "ORD20260709001");
        result.put("logistics_no", "SF1234567890");
        result.put("carrier", "顺丰速运");
        result.put("status", "in_transit");
        result.put("tracks", List.of(
                Map.of("time", "2026-07-09 10:00", "location", "上海仓库", "desc", "已发货"),
                Map.of("time", "2026-07-09 18:00", "location", "上海转运中心", "desc", "已发出"),
                Map.of("time", "2026-07-10 08:00", "location", "南京转运中心", "desc", "运输中")
        ));
        return result;
    }
}
