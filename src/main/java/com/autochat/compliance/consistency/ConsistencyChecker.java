package com.autochat.compliance.consistency;

import com.autochat.agent.llm.LlmClient;
import com.autochat.common.enums.CheckType;
import com.autochat.common.model.CheckResult;
import com.autochat.common.model.Chunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 一致性校验 — 对比 RAG chunks，检查回复是否与知识库矛盾
 */
@Slf4j
@Service
public class ConsistencyChecker {

    private final LlmClient llmClient;

    public ConsistencyChecker(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    public CheckResult check(String reply, List<Chunk> ragChunks) {
        if (ragChunks == null || ragChunks.isEmpty()) {
            return CheckResult.passed();
        }

        String context = ragChunks.stream()
                .map(Chunk::getContent)
                .collect(Collectors.joining("\n---\n"));

        String prompt = String.format(
            "请判断以下客服回复是否与参考知识库内容一致。\n\n" +
            "【知识库内容】\n%s\n\n" +
            "【客服回复】\n%s\n\n" +
            "如果一致回复 PASS，如果不一致指出矛盾点。",
            context, reply
        );

        try {
            String result = llmClient.chat(prompt);
            if (result.contains("PASS")) {
                return CheckResult.passed();
            }
            return CheckResult.failed(CheckType.INCONSISTENCY, "回复与知识库不一致", result);
        } catch (Exception e) {
            log.warn("一致性校验 LLM 调用失败: {}", e.getMessage());
            return CheckResult.passed(); // LLM 调用失败时放行
        }
    }
}
