package com.autochat.intent;

import com.autochat.agent.llm.LlmClient;
import com.autochat.common.model.ChatMessage;
import com.autochat.common.model.IntentResult;
import com.autochat.intent.config.RuleConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 意图识别引擎 — 双通道：规则优先 + LLM 兜底
 */
@Slf4j
@Service
public class IntentRecognizer {

    private final RuleEngine ruleEngine;
    private final LlmClient llmClient;
    private final double confidenceThreshold;

    public IntentRecognizer(RuleEngine ruleEngine, LlmClient llmClient, RuleConfig config) {
        this.ruleEngine = ruleEngine;
        this.llmClient = llmClient;
        this.confidenceThreshold = config.getConfidenceThreshold();
    }

    /**
     * 双通道意图识别
     */
    public IntentResult recognize(String message, List<ChatMessage> context) {
        // 通道1: 规则引擎
        IntentResult result = ruleEngine.match(message);
        if (result != null && result.getConfidence() >= confidenceThreshold) {
            log.info("意图识别(规则): intent={}, confidence={}", result.getIntent(), result.getConfidence());
            return result;
        }

        // 通道2: LLM 分类
        log.debug("规则未命中或置信度不足，调用 LLM 分类");
        IntentResult llmResult = llmClient.classify(message, context, List.of());
        log.info("意图识别(LLM): intent={}, confidence={}", llmResult.getIntent(), llmResult.getConfidence());
        return llmResult;
    }
}
