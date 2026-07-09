package com.autochat.common.enums;

import lombok.Getter;

/**
 * 合规检查类型枚举
 */
@Getter
public enum CheckType {

    SENSITIVE_WORD("SENSITIVE_WORD", "敏感词"),
    COMMITMENT("COMMITMENT", "过度承诺"),
    PRIVACY_LEAK("PRIVACY_LEAK", "隐私泄露"),
    INCONSISTENCY("INCONSISTENCY", "内容不一致"),
    TONE_ISSUE("TONE_ISSUE", "语气问题");

    private final String code;
    private final String description;

    CheckType(String code, String description) {
        this.code = code;
        this.description = description;
    }
}
