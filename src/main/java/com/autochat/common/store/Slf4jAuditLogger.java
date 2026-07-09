package com.autochat.common.store;

import com.autochat.common.model.Chunk;
import com.autochat.common.model.ComplianceResult;
import com.autochat.common.model.IntentResult;
import com.autochat.common.model.ToolCallRecord;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Slf4j 版 AuditLogger — 开发/测试用，生产环境替换为数据库存储
 */
@Slf4j
@Component
@ConditionalOnMissingBean(AuditLogger.class)
public class Slf4jAuditLogger implements AuditLogger {

    @Override
    public void logIntent(String sessionId, Long messageId, IntentResult result, long latencyMs) {
        log.info("[AUDIT] intent: session={}, intent={}, confidence={}, latency={}ms",
                sessionId, result.getIntent(), result.getConfidence(), latencyMs);
    }

    @Override
    public void logRetrieval(String sessionId, Long messageId, List<Chunk> chunks, long latencyMs) {
        log.info("[AUDIT] retrieval: session={}, chunks={}, latency={}ms",
                sessionId, chunks.size(), latencyMs);
    }

    @Override
    public void logToolCall(String sessionId, Long messageId, ToolCallRecord record, long latencyMs) {
        log.info("[AUDIT] tool_call: session={}, tool={}, success={}, latency={}ms",
                sessionId, record.getToolName(), record.isSuccess(), latencyMs);
    }

    @Override
    public void logCompliance(String sessionId, Long messageId, ComplianceResult result, long latencyMs) {
        log.info("[AUDIT] compliance: session={}, passed={}, violations={}, latency={}ms",
                sessionId, result.isPassed(),
                result.getViolations() != null ? result.getViolations().size() : 0,
                latencyMs);
    }

    @Override
    public void logReply(String sessionId, Long messageId, String reply, int tokens, long latencyMs) {
        log.info("[AUDIT] reply: session={}, length={}, latency={}ms", sessionId, reply.length(), latencyMs);
    }
}
