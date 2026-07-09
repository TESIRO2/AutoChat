package com.autochat.common.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 意图识别结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class IntentResult {

    /** 意图编码，如 ORDER_QUERY、FAQ、CHITCHAT */
    private String intent;

    /** 置信度 0~1 */
    private double confidence;

    /** 提取的实体，如 {"order_id": "ORD20260709001"} */
    private Map<String, String> entities;

    /** 原始文本 */
    private String rawText;
}
