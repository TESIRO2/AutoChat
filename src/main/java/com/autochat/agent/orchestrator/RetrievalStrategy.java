package com.autochat.agent.orchestrator;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 检索策略 — 决定对当前意图使用哪些检索手段
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RetrievalStrategy {

    private boolean needRag;
    private boolean needTool;
    private String toolCategory;
    private String ragCollection;
    private Map<String, Object> filters;

    public static RetrievalStrategy rag(String collection) {
        return RetrievalStrategy.builder().needRag(true).ragCollection(collection).build();
    }

    public static RetrievalStrategy tool(String category) {
        return RetrievalStrategy.builder().needTool(true).toolCategory(category).build();
    }

    public static RetrievalStrategy ragAndTool(String collection, String category) {
        return RetrievalStrategy.builder().needRag(true).needTool(true)
                .ragCollection(collection).toolCategory(category).build();
    }

    public static RetrievalStrategy direct() {
        return RetrievalStrategy.builder().build();
    }
}
