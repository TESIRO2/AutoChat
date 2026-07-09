package com.autochat.tools.product;

import java.util.List;
import java.util.Map;

/**
 * 商品服务 API 客户端抽象 — 由外部实现
 */
public interface ProductApiClient {

    List<Map<String, Object>> search(String keyword, String category, Integer limit);
    Map<String, Object> getDetail(String productId);
    Map<String, Object> checkStock(String productId, String skuId);
}
