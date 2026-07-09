package com.autochat.compliance.tone;

import com.autochat.agent.llm.LlmClient;
import com.autochat.common.enums.CheckType;
import com.autochat.common.model.CheckResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 语气风格检查 — LLM Judge
 */
@Slf4j
@Service
public class ToneChecker {

    private final LlmClient llmClient;

    public ToneChecker(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    public CheckResult check(String reply, String brandTone) {
        String tone = brandTone != null ? brandTone : "友好、专业、有耐心";
        String prompt = String.format(
            "请判断以下客服回复的语气是否符合品牌调性。\n\n" +
            "【品牌调性要求】\n%s\n\n" +
            "【客服回复】\n%s\n\n" +
            "如果符合回复 PASS，如果不符合说明问题并给出修改建议。",
            tone, reply
        );

        try {
            String result = llmClient.chat(prompt);
            if (result.contains("PASS")) {
                return CheckResult.passed();
            }
            return CheckResult.failed(CheckType.TONE_ISSUE, "语气不符合品牌调性", result);
        } catch (Exception e) {
            log.warn("语气检查 LLM 调用失败: {}", e.getMessage());
            return CheckResult.passed();
        }
    }
}
