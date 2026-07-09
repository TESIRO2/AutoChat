package com.autochat.tools.order;

import java.util.List;
import java.util.Map;

/**
 * 订单服务 API 客户端抽象 — 由外部实现
 */
public interface OrderApiClient {

    Map<String, Object> queryOrder(String orderId, String userId);
    Map<String, Object> getOrderDetail(String orderId);
    Map<String, Object> createRefund(String orderId, String reason, String amount);
    Map<String, Object> trackLogistics(String orderId);
}
