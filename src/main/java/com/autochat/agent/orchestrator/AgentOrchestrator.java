package com.autochat.agent.orchestrator;

import com.autochat.agent.llm.LlmClient;
import com.autochat.agent.prompt.PromptTemplateManager;
import com.autochat.common.model.*;
import com.autochat.common.store.AuditLogger;
import com.autochat.compliance.ComplianceChecker;
import com.autochat.intent.IntentRecognizer;
import com.autochat.memory.context.SessionContextManager;
import com.autochat.memory.rag.retriever.RAGRetriever;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Agent 编排器 — 串联所有模块，完成端到端流程
 *
 * 流程：消息 → 意图识别 → 记忆加载 → RAG 检索 → 工具调用 → LLM 生成 → 合规审查 → 回复
 */
@Slf4j
@Service
public class AgentOrchestrator {

    private final IntentRecognizer intentRecognizer;
    private final SessionContextManager sessionContext;
    private final RAGRetriever ragRetriever;
    private final ComplianceChecker complianceChecker;
    private final LlmClient llmClient;
    private final PromptTemplateManager promptManager;
    private final AuditLogger auditLogger;

    @Value("${autochat.memory.session.recent-message-limit:10}")
    private int recentMessageLimit;

    @Value("${autochat.memory.rag.retrieval-top-k:5}")
    private int ragTopK;

    public AgentOrchestrator(IntentRecognizer intentRecognizer,
                             SessionContextManager sessionContext,
                             RAGRetriever ragRetriever,
                             ComplianceChecker complianceChecker,
                             LlmClient llmClient,
                             PromptTemplateManager promptManager,
                             AuditLogger auditLogger) {
        this.intentRecognizer = intentRecognizer;
        this.sessionContext = sessionContext;
        this.ragRetriever = ragRetriever;
        this.complianceChecker = complianceChecker;
        this.llmClient = llmClient;
        this.promptManager = promptManager;
        this.auditLogger = auditLogger;
    }

    /**
     * 处理用户消息 — 主入口
     */
    public AgentResponse process(String sessionId, String userMessage) {
        long startTime = System.currentTimeMillis();

        // Step 1: 加载会话上下文
        ConversationContext context = sessionContext.loadContext(sessionId, recentMessageLimit);

        // Step 2: 意图识别
        long intentStart = System.currentTimeMillis();
        IntentResult intent = intentRecognizer.recognize(userMessage, context.getRecentMessages());
        auditLogger.logIntent(sessionId, null, intent, System.currentTimeMillis() - intentStart);
        log.info("意图识别: intent={}, confidence={}, entities={}",
                intent.getIntent(), intent.getConfidence(), intent.getEntities());

        // Step 3: 根据意图决定检索策略
        RetrievalStrategy strategy = decideRetrievalStrategy(intent);

        // Step 4: RAG 检索（如果需要）
        List<Chunk> ragChunks = Collections.emptyList();
        if (strategy.isNeedRag()) {
            long ragStart = System.currentTimeMillis();
            ragChunks = ragRetriever.retrieve(userMessage, strategy.getFilters(), ragTopK);
            auditLogger.logRetrieval(sessionId, null, ragChunks, System.currentTimeMillis() - ragStart);
            log.info("RAG 检索: {} chunks retrieved", ragChunks.size());
        }

        // Step 5: LLM 生成回复
        long llmStart = System.currentTimeMillis();
        String draftReply = generateReply(context, intent, ragChunks, userMessage);
        auditLogger.logReply(sessionId, null, draftReply, 0, System.currentTimeMillis() - llmStart);

        // Step 6: 合规审查
        long complianceStart = System.currentTimeMillis();
        ComplianceContext complianceContext = ComplianceContext.builder()
                .ragChunks(ragChunks)
                .brandTone("友好、专业、有耐心")
                .build();
        ComplianceResult compliance = complianceChecker.check(draftReply, complianceContext);
        auditLogger.logCompliance(sessionId, null, compliance, System.currentTimeMillis() - complianceStart);

        String finalReply;
        if (compliance.isPassed()) {
            finalReply = compliance.getAdjustedReply() != null ? compliance.getAdjustedReply() : draftReply;
        } else {
            finalReply = "您的问题我需要转接人工客服为您处理，请稍等...";
            log.warn("合规审查未通过: {}", compliance.getViolations());
        }

        // Step 7: 保存会话
        sessionContext.saveTurn(sessionId, userMessage, finalReply, intent, null);

        long latency = System.currentTimeMillis() - startTime;
        log.info("请求处理完成: sessionId={}, intent={}, latency={}ms", sessionId, intent.getIntent(), latency);

        return AgentResponse.builder()
                .reply(finalReply)
                .intent(intent)
                .ragChunks(ragChunks)
                .complianceResult(compliance)
                .latencyMs(latency)
                .build();
    }

    /**
     * 根据意图决定检索策略
     */
    private RetrievalStrategy decideRetrievalStrategy(IntentResult intent) {
        return switch (intent.getIntent()) {
            case "PRODUCT_CONSULT", "FAQ" -> RetrievalStrategy.rag("knowledge_base");
            case "ORDER_QUERY", "ORDER_REFUND" -> RetrievalStrategy.tool("order");
            case "TICKET_CREATE", "TICKET_QUERY" -> RetrievalStrategy.tool("ticket");
            case "COMPLAINT" -> RetrievalStrategy.ragAndTool("knowledge_base", "ticket");
            case "CHITCHAT" -> RetrievalStrategy.direct();
            default -> RetrievalStrategy.rag("knowledge_base");
        };
    }

    /**
     * LLM 生成回复
     */
    private String generateReply(ConversationContext context, IntentResult intent,
                                  List<Chunk> ragChunks, String userMessage) {
        // 构建 System Prompt
        String systemPrompt = promptManager.render("system", Map.of(
                "brand", "AutoChat",
                "tone_guidelines", "回复要友好、专业、有耐心，适当使用 emoji"
        ));

        // 构建 Context
        StringBuilder contextBuilder = new StringBuilder();
        if (!ragChunks.isEmpty()) {
            contextBuilder.append("【参考资料】\n");
            for (Chunk chunk : ragChunks) {
                contextBuilder.append("- ").append(chunk.getContent()).append("\n");
            }
        }

        // 如果有 RAG 结果，使用 rag_qa 模板
        if (contextBuilder.length() > 0) {
            return llmClient.chat(systemPrompt, promptManager.render("rag_qa", Map.of(
                    "context", contextBuilder.toString(),
                    "question", userMessage
            )));
        }

        // 否则直接对话
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(ChatMessage.system(systemPrompt));
        messages.addAll(context.getRecentMessages());
        messages.add(ChatMessage.user(userMessage));

        return llmClient.chat(messages);
    }
}
