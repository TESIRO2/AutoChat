package com.autochat.common.enums;

import lombok.Getter;

/**
 * 消息角色枚举
 */
@Getter
public enum MessageRole {

    USER("USER", "用户"),
    ASSISTANT("ASSISTANT", "助手"),
    SYSTEM("SYSTEM", "系统"),
    TOOL("TOOL", "工具");

    private final String code;
    private final String description;

    MessageRole(String code, String description) {
        this.code = code;
        this.description = description;
    }
}
