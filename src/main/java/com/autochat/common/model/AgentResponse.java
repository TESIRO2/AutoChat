package com.autochat.common.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Agent 编排器的最终响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AgentResponse {

    private String reply;
    private IntentResult intent;
    private List<Chunk> ragChunks;
    private List<ToolCallRecord> toolCalls;
    private ComplianceResult complianceResult;
    private long latencyMs;
}
