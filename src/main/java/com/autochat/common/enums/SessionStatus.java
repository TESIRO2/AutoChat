package com.autochat.common.enums;

import lombok.Getter;

/**
 * 会话状态枚举
 */
@Getter
public enum SessionStatus {

    ACTIVE("ACTIVE", "活跃"),
    CLOSED("CLOSED", "已关闭"),
    TRANSFERRED("TRANSFERRED", "已转人工");

    private final String code;
    private final String description;

    SessionStatus(String code, String description) {
        this.code = code;
        this.description = description;
    }
}
