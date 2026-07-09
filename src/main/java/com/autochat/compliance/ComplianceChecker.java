package com.autochat.compliance;

import com.autochat.compliance.consistency.ConsistencyChecker;
import com.autochat.compliance.detector.CommitmentDetector;
import com.autochat.compliance.filter.SensitiveWordFilter;
import com.autochat.compliance.masker.PrivacyMasker;
import com.autochat.compliance.tone.ToneChecker;
import com.autochat.common.model.CheckResult;
import com.autochat.common.model.ComplianceContext;
import com.autochat.common.model.ComplianceResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

/**
 * 合规审查主引擎 — 5 项检查并行执行
 */
@Slf4j
@Service
public class ComplianceChecker {

    private final SensitiveWordFilter sensitiveFilter;
    private final CommitmentDetector commitmentDetector;
    private final PrivacyMasker privacyMasker;
    private final ConsistencyChecker consistencyChecker;
    private final ToneChecker toneChecker;

    public ComplianceChecker(SensitiveWordFilter sensitiveFilter,
                             CommitmentDetector commitmentDetector,
                             PrivacyMasker privacyMasker,
                             ConsistencyChecker consistencyChecker,
                             ToneChecker toneChecker) {
        this.sensitiveFilter = sensitiveFilter;
        this.commitmentDetector = commitmentDetector;
        this.privacyMasker = privacyMasker;
        this.consistencyChecker = consistencyChecker;
        this.toneChecker = toneChecker;
    }

    /**
     * 合规审查主流程
     */
    public ComplianceResult check(String reply, ComplianceContext context) {
        long start = System.currentTimeMillis();

        // 5 项检查并行执行
        CompletableFuture<CheckResult> f1 = CompletableFuture.supplyAsync(() -> sensitiveFilter.check(reply));
        CompletableFuture<CheckResult> f2 = CompletableFuture.supplyAsync(() -> commitmentDetector.check(reply));
        CompletableFuture<CheckResult> f3 = CompletableFuture.supplyAsync(() -> privacyMasker.check(reply));
        CompletableFuture<CheckResult> f4 = CompletableFuture.supplyAsync(() ->
                consistencyChecker.check(reply, context.getRagChunks()));
        CompletableFuture<CheckResult> f5 = CompletableFuture.supplyAsync(() ->
                toneChecker.check(reply, context.getBrandTone()));

        CompletableFuture.allOf(f1, f2, f3, f4, f5).join();

        List<CheckResult> violations = Stream.of(f1, f2, f3, f4, f5)
                .map(CompletableFuture::join)
                .filter(r -> !r.isPassed())
                .toList();

        log.debug("合规检查完成: violations={}, latency={}ms", violations.size(),
                System.currentTimeMillis() - start);

        if (!violations.isEmpty()) {
            // 尝试自动修复
            String fixed = autoFix(reply, violations);
            if (fixed != null) {
                log.info("合规自动修复成功");
                return ComplianceResult.passed(fixed, true);
            }
            // 无法修复 → 转人工
            List<ComplianceResult.Violation> violationList = violations.stream()
                    .map(v -> ComplianceResult.Violation.builder()
                            .type(v.getType()).message(v.getMessage()).detail(v.getDetail()).build())
                    .toList();
            return ComplianceResult.rejected(violationList, "human_handoff");
        }

        return ComplianceResult.passed(reply, false);
    }

    /**
     * 自动修复：敏感词替换、隐私脱敏
     */
    private String autoFix(String reply, List<CheckResult> violations) {
        String fixed = reply;
        for (CheckResult violation : violations) {
            switch (violation.getType()) {
                case SENSITIVE_WORD:
                    fixed = sensitiveFilter.replace(fixed);
                    break;
                case PRIVACY_LEAK:
                    fixed = privacyMasker.mask(fixed);
                    break;
                case COMMITMENT:
                case INCONSISTENCY:
                case TONE_ISSUE:
                    return null; // 这些无法自动修复
            }
        }
        return fixed;
    }
}
