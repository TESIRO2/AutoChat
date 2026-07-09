package com.autochat.tools.product;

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
 * 商品 MCP 工具
 */
@Slf4j
@Configuration
public class ProductTools {

    private final ProductApiClient productApiClient;

    public ProductTools(ProductApiClient productApiClient) {
        this.productApiClient = productApiClient;
    }

    public record ProductSearchRequest(
            @JsonProperty(required = true) @JsonPropertyDescription("搜索关键词") String keyword,
            @JsonProperty(required = false) @JsonPropertyDescription("商品分类") String category,
            @JsonProperty(required = false) @JsonPropertyDescription("返回数量限制") Integer limit
    ) {}

    public record ProductDetailRequest(
            @JsonProperty(required = true) @JsonPropertyDescription("商品ID") String productId
    ) {}

    public record StockCheckRequest(
            @JsonProperty(required = true) @JsonPropertyDescription("商品ID") String productId,
            @JsonProperty(required = false) @JsonPropertyDescription("SKU ID") String skuId
    ) {}

    @Bean
    @Description("搜索商品")
    public Function<ProductSearchRequest, List<Map<String, Object>>> productSearch() {
        return request -> {
            log.info("调用 productSearch: keyword={}", request.keyword());
            return productApiClient.search(request.keyword(), request.category(), request.limit());
        };
    }

    @Bean
    @Description("获取商品详情")
    public Function<ProductDetailRequest, Map<String, Object>> productGet() {
        return request -> {
            log.info("调用 productGet: productId={}", request.productId());
            return productApiClient.getDetail(request.productId());
        };
    }

    @Bean
    @Description("查询库存")
    public Function<StockCheckRequest, Map<String, Object>> stockCheck() {
        return request -> {
            log.info("调用 stockCheck: productId={}, skuId={}", request.productId(), request.skuId());
            return productApiClient.checkStock(request.productId(), request.skuId());
        };
    }
}
