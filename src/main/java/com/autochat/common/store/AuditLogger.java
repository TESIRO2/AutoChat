package com.autochat.common.store;

import com.autochat.common.model.Chunk;
import com.autochat.common.model.ComplianceResult;
import com.autochat.common.model.IntentResult;
import com.autochat.common.model.ToolCallRecord;

import java.util.List;

/**
 * 审计日志接口 — 记录 Agent 决策过程
 */
public interface AuditLogger {

    void logIntent(String sessionId, Long messageId, IntentResult result, long latencyMs);
    void logRetrieval(String sessionId, Long messageId, List<Chunk> chunks, long latencyMs);
    void logToolCall(String sessionId, Long messageId, ToolCallRecord record, long latencyMs);
    void logCompliance(String sessionId, Long messageId, ComplianceResult result, long latencyMs);
    void logReply(String sessionId, Long messageId, String reply, int tokens, long latencyMs);
}
