package com.autochat.common.model;

import com.autochat.common.enums.CheckType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 合规审查结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ComplianceResult {

    /** 是否通过 */
    private boolean passed;

    /** 调整后的回复（自动修复时有值） */
    private String adjustedReply;

    /** 是否经过自动修复 */
    private boolean autoFixed;

    /** 违规项列表 */
    private List<Violation> violations;

    /** 拦截时的降级动作 */
    private String fallbackAction;

    public static ComplianceResult passed(String reply, boolean autoFixed) {
        return ComplianceResult.builder()
                .passed(true).adjustedReply(autoFixed ? reply : null).autoFixed(autoFixed).build();
    }

    public static ComplianceResult rejected(List<Violation> violations, String fallbackAction) {
        return ComplianceResult.builder()
                .passed(false).violations(violations).fallbackAction(fallbackAction).build();
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Violation {
        private CheckType type;
        private String message;
        private String detail;
    }
}
