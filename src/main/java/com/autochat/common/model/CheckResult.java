package com.autochat.common.model;

import com.autochat.common.enums.CheckType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 单项合规检查结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CheckResult {

    private boolean passed;
    private CheckType type;
    private String message;
    private String detail;

    public static CheckResult passed() {
        return CheckResult.builder().passed(true).build();
    }

    public static CheckResult failed(CheckType type, String message) {
        return CheckResult.builder().passed(false).type(type).message(message).build();
    }

    public static CheckResult failed(CheckType type, String message, String detail) {
        return CheckResult.builder().passed(false).type(type).message(message).detail(detail).build();
    }
}
