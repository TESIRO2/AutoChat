package com.autochat.tools.product;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Mock 商品 API — 开发/测试用
 */
@Slf4j
@Component
@ConditionalOnMissingBean(ProductApiClient.class)
public class MockProductApiClient implements ProductApiClient {

    @Override
    public List<Map<String, Object>> search(String keyword, String category, Integer limit) {
        log.debug("Mock productSearch: keyword={}", keyword);
        Map<String, Object> product = new LinkedHashMap<>();
        product.put("product_id", "P001");
        product.put("name", "纯棉T恤 经典款");
        product.put("price", "299.00");
        product.put("category", "服装");
        product.put("colors", List.of("白色", "黑色", "灰色"));
        product.put("sizes", List.of("S", "M", "L", "XL", "XXL"));
        return List.of(product);
    }

    @Override
    public Map<String, Object> getDetail(String productId) {
        log.debug("Mock productGet: productId={}", productId);
        Map<String, Object> detail = new LinkedHashMap<>();
        detail.put("product_id", productId);
        detail.put("name", "纯棉T恤 经典款");
        detail.put("price", "299.00");
        detail.put("description", "100%纯棉面料，舒适透气，经典百搭款式");
        detail.put("colors", List.of("白色", "黑色", "灰色"));
        detail.put("sizes", List.of("S", "M", "L", "XL", "XXL"));
        detail.put("stock_status", "in_stock");
        return detail;
    }

    @Override
    public Map<String, Object> checkStock(String productId, String skuId) {
        log.debug("Mock stockCheck: productId={}, skuId={}", productId, skuId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("product_id", productId);
        result.put("sku_id", skuId != null ? skuId : "SKU001");
        result.put("stock", 100);
        result.put("status", "in_stock");
        return result;
    }
}
