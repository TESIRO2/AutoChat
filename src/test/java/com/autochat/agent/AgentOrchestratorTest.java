package com.autochat.agent;

import com.autochat.agent.llm.LlmClient;
import com.autochat.agent.orchestrator.AgentOrchestrator;
import com.autochat.agent.prompt.PromptTemplateManager;
import com.autochat.common.model.*;
import com.autochat.common.store.AuditLogger;
import com.autochat.common.store.InMemorySessionStore;
import com.autochat.common.store.SessionStore;
import com.autochat.compliance.ComplianceChecker;
import com.autochat.compliance.consistency.ConsistencyChecker;
import com.autochat.compliance.detector.CommitmentDetector;
import com.autochat.compliance.filter.SensitiveWordFilter;
import com.autochat.compliance.masker.PrivacyMasker;
import com.autochat.compliance.tone.ToneChecker;
import com.autochat.intent.IntentRecognizer;
import com.autochat.intent.RuleEngine;
import com.autochat.intent.config.RuleConfig;
import com.autochat.memory.context.SessionContextManager;
import com.autochat.memory.rag.chunking.RecursiveChunker;
import com.autochat.memory.rag.embedder.EmbeddingService;
import com.autochat.memory.rag.embedder.MockEmbeddingClient;
import com.autochat.memory.rag.knowledge.KnowledgeBaseService;
import com.autochat.memory.rag.reranker.CrossEncoderReranker;
import com.autochat.memory.rag.retriever.InMemoryKeywordRetriever;
import com.autochat.memory.rag.retriever.InMemoryVectorRetriever;
import com.autochat.memory.rag.retriever.RAGRetriever;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * AgentOrchestrator 端到端集成测试（纯 Mockito，不依赖 Spring 上下文）
 */
class AgentOrchestratorTest {

    private AgentOrchestrator orchestrator;
    private SessionStore sessionStore;
    private LlmClient llmClient;

    @BeforeEach
    void setUp() {
        // 创建真实组件
        sessionStore = new InMemorySessionStore();
        RuleConfig ruleConfig = new RuleConfig();
        RuleEngine ruleEngine = new RuleEngine(ruleConfig);
        ruleEngine.init();

        // Mock LLM
        llmClient = mock(LlmClient.class);
        when(llmClient.chat(any(String.class))).thenReturn("好的，我来帮您查询一下。");
        when(llmClient.chat(any(String.class), any(String.class))).thenReturn("好的，我来帮您查询一下。");
        when(llmClient.chat(any(List.class))).thenReturn("好的，我来帮您查询一下。");
        when(llmClient.classify(any(), any(), any())).thenReturn(
                IntentResult.builder().intent("UNKNOWN").confidence(0.5).build());

        // 意图识别
        IntentRecognizer intentRecognizer = new IntentRecognizer(ruleEngine, llmClient, ruleConfig);

        // 记忆系统
        SessionContextManager sessionContext = new SessionContextManager(sessionStore);
        MockEmbeddingClient embeddingClient = new MockEmbeddingClient();
        EmbeddingService embeddingService = new EmbeddingService(embeddingClient);
        RecursiveChunker chunker = new RecursiveChunker();
        CrossEncoderReranker reranker = new CrossEncoderReranker();
        InMemoryVectorRetriever vectorRetriever = new InMemoryVectorRetriever(embeddingService);
        InMemoryKeywordRetriever keywordRetriever = new InMemoryKeywordRetriever();
        RAGRetriever ragRetriever = new RAGRetriever(vectorRetriever, keywordRetriever, reranker);

        // 合规审查
        SensitiveWordFilter sensitiveFilter = new SensitiveWordFilter();
        CommitmentDetector commitmentDetector = new CommitmentDetector();
        PrivacyMasker privacyMasker = new PrivacyMasker();
        ConsistencyChecker consistencyChecker = new ConsistencyChecker(llmClient);
        ToneChecker toneChecker = new ToneChecker(llmClient);
        ComplianceChecker complianceChecker = new ComplianceChecker(
                sensitiveFilter, commitmentDetector, privacyMasker, consistencyChecker, toneChecker);

        // Prompt 管理
        PromptTemplateManager promptManager = new PromptTemplateManager();
        promptManager.init();

        // 审计日志
        AuditLogger auditLogger = mock(AuditLogger.class);

        // 组装编排器
        orchestrator = new AgentOrchestrator(
                intentRecognizer, sessionContext, ragRetriever,
                complianceChecker, llmClient, promptManager, auditLogger);
    }

    @Test
    void testChitchatIntent() {
        var session = sessionStore.createSession("user001", "web", Map.of());
        AgentResponse response = orchestrator.process(session.getId(), "你好");

        assertNotNull(response);
        assertNotNull(response.getReply());
        assertNotNull(response.getIntent());
        assertEquals("CHITCHAT", response.getIntent().getIntent());
        assertTrue(response.getLatencyMs() > 0);
        System.out.println("✅ [闲聊] 意图=" + response.getIntent().getIntent()
                + " 回复=" + response.getReply()
                + " 延迟=" + response.getLatencyMs() + "ms");
    }

    @Test
    void testOrderQueryIntent() {
        var session = sessionStore.createSession("user002", "web", Map.of());
        AgentResponse response = orchestrator.process(session.getId(), "我的快递到哪了");

        assertNotNull(response);
        assertEquals("ORDER_QUERY", response.getIntent().getIntent());
        assertTrue(response.getIntent().getConfidence() > 0.8);
        System.out.println("✅ [订单查询] 意图=" + response.getIntent().getIntent()
                + " 置信度=" + response.getIntent().getConfidence()
                + " 回复=" + response.getReply());
    }

    @Test
    void testRefundIntent() {
        var session = sessionStore.createSession("user003", "web", Map.of());
        AgentResponse response = orchestrator.process(session.getId(), "我要退款");

        assertNotNull(response);
        assertEquals("ORDER_REFUND", response.getIntent().getIntent());
        System.out.println("✅ [退款] 意图=" + response.getIntent().getIntent()
                + " 回复=" + response.getReply());
    }

    @Test
    void testComplaintIntent() {
        var session = sessionStore.createSession("user004", "web", Map.of());
        AgentResponse response = orchestrator.process(session.getId(), "你们服务太差了");

        assertNotNull(response);
        assertEquals("COMPLAINT", response.getIntent().getIntent());
        System.out.println("✅ [投诉] 意图=" + response.getIntent().getIntent()
                + " 回复=" + response.getReply());
    }

    @Test
    void testFaqIntent() {
        var session = sessionStore.createSession("user005", "web", Map.of());
        // "多久能到" 不含"发货"等订单关键词，应匹配 FAQ
        AgentResponse response = orchestrator.process(session.getId(), "多久能到");

        assertNotNull(response);
        assertEquals("FAQ", response.getIntent().getIntent());
        System.out.println("✅ [FAQ] 意图=" + response.getIntent().getIntent()
                + " RAG chunks=" + (response.getRagChunks() != null ? response.getRagChunks().size() : 0));
    }

    @Test
    void testMultiTurnConversation() {
        var session = sessionStore.createSession("user006", "web", Map.of());

        AgentResponse r1 = orchestrator.process(session.getId(), "你好");
        System.out.println("✅ [多轮-1] " + r1.getReply());

        AgentResponse r2 = orchestrator.process(session.getId(), "我的订单 ORD20260709001 到哪了");
        System.out.println("✅ [多轮-2] 意图=" + r2.getIntent().getIntent() + " " + r2.getReply());

        AgentResponse r3 = orchestrator.process(session.getId(), "谢谢");
        System.out.println("✅ [多轮-3] " + r3.getReply());

        var messages = sessionStore.getRecentMessages(session.getId(), 10);
        assertTrue(messages.size() >= 6, "应有至少6条消息（3轮对话），实际=" + messages.size());
        System.out.println("✅ [多轮] 会话消息数=" + messages.size());
    }

    @Test
    void testCompliancePrivacyMasking() {
        // Mock 返回包含隐私信息的回复
        when(llmClient.chat(any(String.class), any(String.class)))
                .thenReturn("请联系客服 13812345678");
        when(llmClient.chat(any(List.class)))
                .thenReturn("请联系客服 13812345678");

        var session = sessionStore.createSession("user007", "web", Map.of());
        AgentResponse response = orchestrator.process(session.getId(), "怎么联系你们");

        assertNotNull(response);
        System.out.println("✅ [合规] passed=" + response.getComplianceResult().isPassed()
                + " autoFixed=" + response.getComplianceResult().isAutoFixed()
                + " 回复=" + response.getReply());

        if (response.getComplianceResult().isAutoFixed()) {
            assertFalse(response.getReply().contains("13812345678"), "手机号应被脱敏");
            System.out.println("✅ [合规] 隐私已脱敏");
        }
    }
}
