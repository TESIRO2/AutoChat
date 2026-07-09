package com.autochat.common.enums;

import lombok.Getter;

/**
 * 意图类型枚举
 */
@Getter
public enum IntentType {

    ORDER_QUERY("ORDER_QUERY", "订单查询"),
    ORDER_REFUND("ORDER_REFUND", "退款/退货"),
    TICKET_CREATE("TICKET_CREATE", "创建工单"),
    TICKET_QUERY("TICKET_QUERY", "工单查询"),
    PRODUCT_CONSULT("PRODUCT_CONSULT", "商品咨询"),
    FAQ("FAQ", "常见问题"),
    COMPLAINT("COMPLAINT", "投诉建议"),
    CHITCHAT("CHITCHAT", "闲聊"),
    UNKNOWN("UNKNOWN", "未知意图");

    private final String code;
    private final String description;

    IntentType(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public static IntentType fromCode(String code) {
        for (IntentType type : values()) {
            if (type.code.equals(code)) return type;
        }
        return UNKNOWN;
    }
}
