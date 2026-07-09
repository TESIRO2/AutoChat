package com.autochat.compliance.detector;

import com.autochat.common.enums.CheckType;
import com.autochat.common.model.CheckResult;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 过度承诺检测 — 规则检测
 */
@Service
public class CommitmentDetector {

    private static final List<String> COMMITMENT_KEYWORDS = List.of(
        "保证", "一定", "肯定", "绝对", "百分之百", "包退", "包换",
        "永久", "终身", "无条件", "全额赔偿", "双倍赔偿"
    );

    public CheckResult check(String text) {
        for (String keyword : COMMITMENT_KEYWORDS) {
            if (text.contains(keyword)) {
                return CheckResult.failed(CheckType.COMMITMENT,
                        "包含过度承诺词汇: " + keyword,
                        "建议使用更谨慎的表述，如'我们会尽力'、'按照政策'");
            }
        }
        return CheckResult.passed();
    }
}
