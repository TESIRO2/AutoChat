# AutoChat Agent — 电商智能客服 Agent 架构设计

> 版本：v0.2 | 日期：2026-07-10 | 作者：AutoChat Team

---

## 一、项目概述

AutoChat Agent 是一个面向电商场景的智能客服 Agent 核心引擎，负责：

- **意图识别**：自动识别用户消息意图（订单查询、退款、商品咨询等）
- **记忆系统**：短期记忆（会话上下文）+ 长期记忆（RAG 知识库检索）
- **工具调用**：通过 MCP 协议调用外部服务（订单、工单、商品等）
- **合规审查**：回复前完成敏感词过滤、承诺检测、隐私脱敏等合规检查
- **编排调度**：串联以上模块，完成从用户消息到合规回复的端到端流程

> **注意**：本文档只设计 Agent 核心模块，不涉及后端基础设施（网关、数据库、消息队列、部署等）。Agent 通过接口与外部系统交互，具体存储和网关实现由外部提供。

---

## 二、系统架构总览

```
┌─────────────────────────────────────────────────────────────────────┐
│                        外部系统 (External)                           │
│          网关 / WebSocket / HTTP / 企微 / 飞书 / 数据库              │
└──────────────────────────┬──────────────────────────────────────────┘
                           │  通过接口调用
                           ▼
┌─────────────────────────────────────────────────────────────────────┐
│                    AutoChat Agent (核心引擎)                          │
│                                                                     │
│  ┌───────────────────────────────────────────────────────────────┐  │
│  │                  Agent Orchestrator (编排器)                    │  │
│  │                                                               │  │
│  │   ┌───────────┐  ┌───────────┐  ┌───────────┐  ┌──────────┐  │  │
│  │   │ 意图识别    │→│ 记忆检索    │→│ 工具调用    │→│ 合规审查   │  │  │
│  │   │ Intent    │  │ Memory    │  │ ToolExec   │  │Compliance│  │  │
│  │   └───────────┘  └───────────┘  └───────────┘  └──────────┘  │  │
│  └───────────────────────────────────────────────────────────────┘  │
│                           │                                         │
│          ┌────────────────┼────────────────┐                        │
│          ▼                ▼                ▼                        │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐              │
│  │  Memory Layer │  │  Tool Layer  │  │  LLM Layer   │              │
│  │  记忆层        │  │  工具层       │  │  大模型层      │              │
│  └──────────────┘  └──────────────┘  └──────────────┘              │
└─────────────────────────────────────────────────────────────────────┘
```

**核心原则：Agent 只负责编排和智能决策，数据存储和外部通信由接口抽象。**

---

## 三、接口定义 — 与外部系统的边界

Agent 模块通过以下接口与外部系统交互，具体实现由外部提供。

### 3.1 会话存储接口

```java
/**
 * 会话存储抽象 — 由外部实现（MySQL+Redis / MongoDB / 内存等）
 */
public interface SessionStore {

    /** 创建新会话 */
    Session createSession(String userId, String channel, Map<String, Object> metadata);

    /** 获取会话 */
    Session getSession(String sessionId);

    /** 更新会话状态 */
    void updateSessionStatus(String sessionId, SessionStatus status);

    /** 追加消息到会话 */
    void appendMessage(String sessionId, ChatMessage message);

    /** 获取最近 N 条消息 */
    List<ChatMessage> getRecentMessages(String sessionId, int limit);

    /** 搜索历史消息 */
    List<ChatMessage> searchMessages(String sessionId, String keyword, int limit);
}

@Data
public class Session {
    private String id;
    private String userId;
    private String channel;
    private SessionStatus status;
    private Map<String, Object> metadata;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

@Data
public class ChatMessage {
    private Long id;
    private String sessionId;
    private MessageRole role;       // USER / ASSISTANT / SYSTEM / TOOL
    private String content;
    private String intent;
    private Map<String, String> entities;
    private List<ToolCallRecord> toolCalls;
    private LocalDateTime createdAt;
}
```

### 3.2 审计日志接口

```java
/**
 * 审计日志接口 — 记录 Agent 决策过程
 */
public interface AuditLogger {

    /** 记录意图识别结果 */
    void logIntent(String sessionId, Long messageId, IntentResult result, long latencyMs);

    /** 记录 RAG 检索结果 */
    void logRetrieval(String sessionId, Long messageId, List<Chunk> chunks, long latencyMs);

    /** 记录工具调用 */
    void logToolCall(String sessionId, Long messageId, ToolCallRecord record, long latencyMs);

    /** 记录合规检查结果 */
    void logCompliance(String sessionId, Long messageId, ComplianceResult result, long latencyMs);

    /** 记录最终回复 */
    void logReply(String sessionId, Long messageId, String reply, int tokens, long latencyMs);
}
```

---

## 四、核心模块设计

### 4.1 意图识别模块 (Intent Recognition)

```
用户消息
    │
    ▼
┌──────────────────────────────┐
│      意图识别引擎              │
│  ┌────────────────────────┐  │
│  │ 1. 规则匹配 (关键词/正则) │  │  ← 高频意图快速命中
│  └──────────┬─────────────┘  │
│             │ 未命中          │
│  ┌──────────▼─────────────┐  │
│  │ 2. LLM 意图分类         │  │  ← 复杂语义理解
│  │    (Function Calling)   │  │
│  └──────────┬─────────────┘  │
│             │                │
│  ┌──────────▼─────────────┐  │
│  │ 3. 置信度校验            │  │  ← 低于阈值转人工
│  └────────────────────────┘  │
└──────────────────────────────┘
```

**意图分类表：**

| 意图编码 | 意图名称 | 示例话术 | 触发工具 |
|---------|---------|---------|---------|
| `ORDER_QUERY` | 订单查询 | "我的快递到哪了" | order.query |
| `ORDER_REFUND` | 退款/退货 | "我要退款" | order.refund |
| `TICKET_CREATE` | 创建工单 | "我要投诉" | ticket.create |
| `TICKET_QUERY` | 工单查询 | "我的工单处理了吗" | ticket.query |
| `PRODUCT咨询` | 商品咨询 | "这个有红色吗" | rag.retrieve |
| `FAQ` | 常见问题 | "多久能发货" | rag.retrieve |
| `COMPLAINT` | 投诉建议 | "服务太差了" | ticket.create + escalate |
| `CHITCHAT` | 闲聊 | "你好" | direct_reply |
| `UNKNOWN` | 未知意图 | — | human_handoff |

**实现方案：**

```java
@Data
public class IntentResult {
    private String intent;          // 意图编码
    private double confidence;      // 置信度 0~1
    private Map<String, String> entities; // 提取的实体 {"order_id": "xxx", "product_id": "xxx"}
    private String rawText;         // 原始文本
}

@Service
public class IntentRecognizer {

    @Autowired
    private RuleEngine ruleEngine;
    @Autowired
    private LlmClient llmClient;

    /**
     * 双通道意图识别：规则优先 + LLM 兜底
     */
    public IntentResult recognize(String message, List<ChatMessage> context) {
        // 通道1: 规则引擎 (高频 pattern 快速命中)
        IntentResult result = ruleEngine.match(message);
        if (result != null && result.getConfidence() > 0.9) {
            return result;
        }

        // 通道2: LLM Function Calling
        return llmClient.classify(message, context, INTENT_TOOLS);
    }
}
```

**规则引擎：**

```java
@Service
public class RuleEngine {

    private final List<IntentRule> rules;

    /**
     * 加载规则列表（从配置文件或数据库）
     */
    public RuleEngine(RuleConfig config) {
        this.rules = config.getRules().stream()
                .map(r -> new IntentRule(r.getPattern(), r.getIntent(), r.getPriority()))
                .sorted(Comparator.comparingInt(IntentRule::getPriority).reversed())
                .collect(Collectors.toList());
    }

    /**
     * 规则匹配：正则 + 关键词
     */
    public IntentResult match(String message) {
        for (IntentRule rule : rules) {
            Matcher matcher = rule.getPattern().matcher(message);
            if (matcher.find()) {
                IntentResult result = new IntentResult();
                result.setIntent(rule.getIntent());
                result.setConfidence(rule.getConfidence());
                result.setEntities(extractEntities(matcher, rule));
                result.setRawText(message);
                return result;
            }
        }
        return null;
    }

    private Map<String, String> extractEntities(Matcher matcher, IntentRule rule) {
        Map<String, String> entities = new HashMap<>();
        // 从正则分组中提取实体
        for (String groupName : rule.getEntityGroups()) {
            try {
                String value = matcher.group(groupName);
                if (value != null) {
                    entities.put(groupName, value);
                }
            } catch (IllegalArgumentException ignored) {}
        }
        return entities;
    }
}

@Data
@AllArgsConstructor
public class IntentRule {
    private Pattern pattern;
    private String intent;
    private int priority;
    private double confidence;
    private List<String> entityGroups;
}
```

---

### 4.2 记忆系统 (Memory System)

```
┌─────────────────────────────────────────────────────────────┐
│                      Memory System                          │
│                                                             │
│  ┌─────────────────────────┐  ┌──────────────────────────┐ │
│  │    短期记忆 (STM)        │  │    长期记忆 (LTM)         │ │
│  │                         │  │                          │ │
│  │  SessionStore 接口      │  │  ┌────────────────────┐  │ │
│  │  (由外部实现)            │  │  │  RAG (向量数据库)    │  │ │
│  │                         │  │  │                    │  │ │
│  │  • 当前会话上下文        │  │  │  ┌──────────────┐  │  │ │
│  │  • 最近N轮对话          │  │  │  │ 切片存储      │  │  │ │
│  │  • 用户临时状态          │  │  │  │ (Chunking)   │  │  │ │
│  │                         │  │  │  └──────────────┘  │  │ │
│  │                         │  │  │                    │  │ │
│  │                         │  │  │  ┌──────────────┐  │  │ │
│  │                         │  │  │  │ 多路召回      │  │  │ │
│  │                         │  │  │  │ (Multi-Route) │  │  │ │
│  │                         │  │  │  └──────────────┘  │  │ │
│  │                         │  │  └────────────────────┘  │ │
│  │                         │  │                          │ │
│  │                         │  │  • 商品知识库             │ │
│  │                         │  │  • FAQ 知识库            │ │
│  │                         │  │  • 政策/规则库           │ │
│  │                         │  │  • 历史对话摘要          │ │
│  └─────────────────────────┘  └──────────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
```

#### 4.2.1 短期记忆 — SessionStore 接口

短期记忆通过 `SessionStore` 接口抽象，Agent 不关心底层存储实现。

```java
/**
 * 会话上下文管理器 — 封装短期记忆的读写逻辑
 */
@Service
public class SessionContextManager {

    @Autowired
    private SessionStore sessionStore;

    /**
     * 加载会话上下文（用于构建 LLM Prompt）
     * 包含：系统消息 + 最近 N 轮对话 + 用户信息
     */
    public ConversationContext loadContext(String sessionId, int recentLimit) {
        Session session = sessionStore.getSession(sessionId);
        List<ChatMessage> recentMessages = sessionStore.getRecentMessages(sessionId, recentLimit);

        return ConversationContext.builder()
                .sessionId(sessionId)
                .userId(session.getUserId())
                .channel(session.getChannel())
                .recentMessages(recentMessages)
                .metadata(session.getMetadata())
                .build();
    }

    /**
     * 保存一轮对话（用户消息 + Agent 回复）
     */
    public void saveTurn(String sessionId, String userMessage, String agentReply,
                         IntentResult intent, List<ToolCallRecord> toolCalls) {
        // 保存用户消息
        ChatMessage userMsg = new ChatMessage();
        userMsg.setRole(MessageRole.USER);
        userMsg.setContent(userMessage);
        userMsg.setIntent(intent != null ? intent.getIntent() : null);
        userMsg.setEntities(intent != null ? intent.getEntities() : null);
        sessionStore.appendMessage(sessionId, userMsg);

        // 保存 Agent 回复
        ChatMessage agentMsg = new ChatMessage();
        agentMsg.setRole(MessageRole.ASSISTANT);
        agentMsg.setContent(agentReply);
        agentMsg.setToolCalls(toolCalls);
        sessionStore.appendMessage(sessionId, agentMsg);
    }
}
```

#### 4.2.2 长期记忆 — RAG

**切片策略：**

```java
public enum ChunkingStrategy {
    /** 固定窗口切片 — 适合 FAQ / 政策文档 */
    FIXED_WINDOW(512, 64),

    /** 语义切片 — 适合商品描述 / 长文档 */
    SEMANTIC(0.85),

    /** 按段落/标题切片 — 适合结构化文档 */
    STRUCTURED,

    /** 滑动窗口 + 递归分割 */
    RECURSIVE(512, "\n\n", "\n", "。", "，");

    private int chunkSize;
    private int overlap;
    private double similarityThreshold;
    private String[] separators;

    ChunkingStrategy() {}
    ChunkingStrategy(int chunkSize, int overlap) { ... }
    ChunkingStrategy(double threshold) { ... }
    ChunkingStrategy(int chunkSize, String... separators) { ... }
}

/**
 * 递归切片器 — 默认实现
 */
@Service
public class RecursiveChunker {

    /**
     * 递归分割文本为 chunks
     */
    public List<Chunk> chunk(String text, ChunkingStrategy strategy) {
        return recursiveSplit(text, Arrays.asList(strategy.getSeparators()), strategy.getChunkSize(), strategy.getOverlap());
    }

    private List<Chunk> recursiveSplit(String text, List<String> separators, int chunkSize, int overlap) {
        if (text.length() <= chunkSize) {
            return List.of(createChunk(text));
        }

        String separator = separators.isEmpty() ? "" : separators.get(0);
        List<String> splits = splitBySeparator(text, separator);
        List<Chunk> chunks = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();

        for (String split : splits) {
            if (buffer.length() + split.length() > chunkSize && buffer.length() > 0) {
                chunks.add(createChunk(buffer.toString().trim()));
                // 保留 overlap
                String trimmed = buffer.toString();
                buffer = new StringBuilder(trimmed.substring(Math.max(0, trimmed.length() - overlap)));
            }
            buffer.append(split).append(separator);
        }
        if (buffer.length() > 0) {
            chunks.add(createChunk(buffer.toString().trim()));
        }

        return chunks;
    }
}
```

**Embedding 服务：**

```java
/**
 * Embedding 服务 — 将文本转为向量
 */
@Service
public class EmbeddingService {

    @Autowired
    private EmbeddingClient embeddingClient; // 可切换 BGE-M3 / text-embedding-3 等

    /**
     * 单条文本 Embedding
     */
    public float[] embed(String text) {
        return embeddingClient.embed(text);
    }

    /**
     * 批量 Embedding
     */
    public List<float[]> embedBatch(List<String> texts) {
        return embeddingClient.embedBatch(texts);
    }
}

/**
 * Embedding 客户端抽象 — 支持多模型切换
 */
public interface EmbeddingClient {
    float[] embed(String text);
    List<float[]> embedBatch(List<String> texts);
    int dimensions();
}
```

**多路召回检索：**

```
用户 Query
    │
    ├──────────────────────┬──────────────────────┬──────────────────────┐
    ▼                      ▼                      ▼                      ▼
┌────────────┐     ┌────────────┐        ┌────────────┐        ┌────────────┐
│ 向量召回    │     │ 关键词召回   │        │ 知识图谱召回 │        │ 混合排序    │
│ (Dense)    │     │ (Sparse)   │        │ (KG)       │        │ (Reranker) │
│            │     │            │        │            │        │            │
│ Embedding  │     │ BM25 /     │        │ 实体-关系   │        │ Cross-     │
│ Cosine Sim │     │ TF-IDF     │        │ 路径匹配    │        │ Encoder    │
│ Top-K=20   │     │ Top-K=20   │        │ Top-K=10   │        │ Top-K=5    │
└─────┬──────┘     └─────┬──────┘        └─────┬──────┘        └─────┬──────┘
      │                  │                     │                     │
      └──────────────────┴─────────────────────┘                     │
                              │                                      │
                              ▼                                      │
                    ┌──────────────────┐                              │
                    │  合并去重 + 初排   │──────────────────────────────┘
                    └──────────────────┘                              │
                                                                     ▼
                                                            ┌────────────────┐
                                                            │  最终 Top-K 结果 │
                                                            └────────────────┘
```

```java
@Service
public class RAGRetriever {

    @Autowired
    private VectorRetriever denseRetriever;      // 向量召回
    @Autowired
    private KeywordRetriever sparseRetriever;    // 关键词召回
    @Autowired
    private KnowledgeGraphRetriever kgRetriever; // 知识图谱召回（可选）
    @Autowired
    private CrossEncoderReranker reranker;       // 精排重排

    /**
     * 多路召回检索
     */
    public List<Chunk> retrieve(String query, Map<String, Object> filters, int topK) {
        // 多路并发召回
        CompletableFuture<List<Chunk>> denseFuture =
            CompletableFuture.supplyAsync(() -> denseRetriever.search(query, filters, 20));
        CompletableFuture<List<Chunk>> sparseFuture =
            CompletableFuture.supplyAsync(() -> sparseRetriever.search(query, filters, 20));
        CompletableFuture<List<Chunk>> kgFuture =
            CompletableFuture.supplyAsync(() -> kgRetriever.search(query, filters, 10));

        CompletableFuture.allOf(denseFuture, sparseFuture, kgFuture).join();

        // 合并去重
        List<Chunk> merged = mergeAndDedup(
            denseFuture.join(), sparseFuture.join(), kgFuture.join()
        );

        // Rerank 精排
        return reranker.rerank(query, merged, topK);
    }

    private List<Chunk> mergeAndDedup(List<Chunk>... results) {
        return Arrays.stream(results)
                .flatMap(Collection::stream)
                .collect(Collectors.toMap(
                    Chunk::getId, Function.identity(),
                    (existing, replacement) -> existing
                ))
                .values().stream().collect(Collectors.toList());
    }
}
```

**向量召回接口：**

```java
/**
 * 向量召回抽象 — 支持 Milvus / Pinecone / Weaviate 等
 */
public interface VectorRetriever {
    List<Chunk> search(String query, Map<String, Object> filters, int topK);
    void upsert(String collection, List<Chunk> chunks);
    void delete(String collection, List<String> ids);
}

/**
 * 关键词召回抽象 — 支持 BM25 / Elasticsearch 等
 */
public interface KeywordRetriever {
    List<Chunk> search(String query, Map<String, Object> filters, int topK);
}

/**
 * 知识图谱召回抽象（可选）— 支持 Neo4j 等
 */
public interface KnowledgeGraphRetriever {
    List<Chunk> search(String query, Map<String, Object> filters, int topK);
}
```

**知识库管理：**

```java
/**
 * 知识库管理 — 文档导入、切片、索引
 */
@Service
public class KnowledgeBaseService {

    @Autowired
    private RecursiveChunker chunker;
    @Autowired
    private EmbeddingService embeddingService;
    @Autowired
    private VectorRetriever vectorRetriever;

    /**
     * 导入文档到知识库
     * 流程：文档 → 切片 → Embedding → 存入向量数据库
     */
    public ImportResult importDocument(String collection, String documentId,
                                        String content, ChunkingStrategy strategy,
                                        Map<String, Object> metadata) {
        // 1. 切片
        List<Chunk> chunks = chunker.chunk(content, strategy);

        // 2. 批量 Embedding
        List<float[]> embeddings = embeddingService.embedBatch(
            chunks.stream().map(Chunk::getContent).collect(Collectors.toList())
        );

        // 3. 绑定向量到 Chunk
        for (int i = 0; i < chunks.size(); i++) {
            chunks.get(i).setEmbedding(embeddings.get(i));
            chunks.get(i).setDocumentId(documentId);
            chunks.get(i).setMetadata(metadata);
        }

        // 4. 存入向量数据库
        vectorRetriever.upsert(collection, chunks);

        return new ImportResult(documentId, chunks.size());
    }

    /**
     * 删除文档
     */
    public void deleteDocument(String collection, String documentId) {
        vectorRetriever.delete(collection, List.of(documentId));
    }
}
```

---

### 4.3 工具层 — MCP 服务 (Tool Layer)

```
┌─────────────────────────────────────────────────────────────┐
│                    MCP Server (工具层)                        │
│                                                             │
│  ┌─────────────────────────────────────────────────────┐    │
│  │                 MCP Protocol Adapter                 │    │
│  │            (JSON-RPC 2.0 over stdio/SSE)             │    │
│  └────────┬──────────────────┬──────────────────────────┘    │
│           │                  │                              │
│  ┌────────▼────────┐ ┌──────▼──────────┐ ┌──────────────┐  │
│  │  Order Service  │ │ Ticket Service  │ │ Product Svc  │  │
│  │  订单服务        │ │  工单服务        │ │ 商品服务      │  │
│  │                 │ │                 │ │              │  │
│  │ • order.query   │ │ • ticket.create │ │ • product.get│  │
│  │ • order.detail  │ │ • ticket.query  │ │ • product.   │  │
│  │ • order.refund  │ │ • ticket.update │ │   search     │  │
│  │ • order.cancel  │ │ • ticket.close  │ │ • stock.check│  │
│  │ • logistics.track│ │ • ticket.list   │ │              │  │
│  └─────────────────┘ └─────────────────┘ └──────────────┘  │
└─────────────────────────────────────────────────────────────┘
```

**MCP 工具定义示例：**

```java
// tools/OrderTools.java
@Component
public class OrderTools {

    @Autowired
    private OrderApiClient orderApiClient;

    @Tool(name = "order_query", description = "查询订单信息")
    public OrderQueryResult orderQuery(
            @Param(value = "order_id", required = false, description = "订单编号，精确查询") String orderId,
            @Param(value = "user_id", required = false, description = "用户ID，查询该用户所有订单") String userId) {
        return orderApiClient.queryOrder(orderId, userId);
    }

    @Tool(name = "order_refund", description = "发起退款申请")
    public RefundResult orderRefund(
            @Param("order_id") String orderId,
            @Param("reason") String reason,
            @Param(value = "amount", required = false, description = "退款金额，为空则全额退款") BigDecimal amount) {
        return orderApiClient.createRefund(orderId, reason, amount);
    }

    @Tool(name = "logistics_track", description = "查询物流轨迹")
    public LogisticsResult logisticsTrack(
            @Param("order_id") String orderId) {
        return orderApiClient.trackLogistics(orderId);
    }
}

// tools/TicketTools.java
@Component
public class TicketTools {

    @Autowired
    private TicketApiClient ticketApiClient;

    @Tool(name = "ticket_create", description = "创建工单")
    public TicketCreateResult ticketCreate(
            @Param("user_id") String userId,
            @Param("category") String category,
            @Param("description") String description,
            @Param(value = "order_id", required = false) String orderId,
            @Param(value = "priority", required = false) String priority) {
        return ticketApiClient.create(userId, category, description, orderId, priority);
    }

    @Tool(name = "ticket_query", description = "查询工单")
    public List<TicketInfo> ticketQuery(
            @Param(value = "ticket_id", required = false) String ticketId,
            @Param(value = "user_id", required = false) String userId,
            @Param(value = "status", required = false) String status) {
        return ticketApiClient.query(ticketId, userId, status);
    }

    @Tool(name = "ticket_update", description = "更新工单")
    public TicketUpdateResult ticketUpdate(
            @Param("ticket_id") String ticketId,
            @Param(value = "status", required = false) String status,
            @Param(value = "add_comment", required = false) String addComment,
            @Param(value = "assignee", required = false) String assignee) {
        return ticketApiClient.update(ticketId, status, addComment, assignee);
    }
}

// tools/ProductTools.java
@Component
public class ProductTools {

    @Autowired
    private ProductApiClient productApiClient;

    @Tool(name = "product_search", description = "搜索商品")
    public List<ProductInfo> productSearch(
            @Param("keyword") String keyword,
            @Param(value = "category", required = false) String category,
            @Param(value = "limit", required = false) Integer limit) {
        return productApiClient.search(keyword, category, limit);
    }

    @Tool(name = "product_get", description = "获取商品详情")
    public ProductDetail productGet(
            @Param("product_id") String productId) {
        return productApiClient.getDetail(productId);
    }

    @Tool(name = "stock_check", description = "查询库存")
    public StockInfo stockCheck(
            @Param("product_id") String productId,
            @Param(value = "sku_id", required = false) String skuId) {
        return productApiClient.checkStock(productId, skuId);
    }
}
```

**MCP Server 配置：**

```java
@Configuration
public class McpServerConfig {

    /**
     * 注册 MCP 工具到 Spring AI MCP Server
     */
    @Bean
    public McpServer mcpServer(List<Object> toolBeans) {
        McpServer server = McpServer.builder()
                .transport(McpServerTransport.stdio())
                .tools(toolBeans)
                .build();
        return server;
    }
}
```

---

### 4.4 合规审查模块 (Compliance Review)

```
┌─────────────────────────────────────────────────────────────┐
│                    合规审查流水线                              │
│                                                             │
│  Agent 生成回复                                              │
│       │                                                     │
│       ▼                                                     │
│  ┌───────────────┐                                          │
│  │ 1. 敏感词过滤   │  ← 广告法禁用词 / 政治敏感 / 色情暴力      │
│  │    (DFA 算法)  │     维护敏感词库                          │
│  └───────┬───────┘                                          │
│          │ 通过                                              │
│          ▼                                                  │
│  ┌───────────────┐                                          │
│  │ 2. 承诺检测     │  ← "一定"、"保证"、"肯定" 等过度承诺       │
│  │    (规则+LLM)  │     避免客服做出无法兑现的承诺              │
│  └───────┬───────┘                                          │
│          │ 通过                                              │
│          ▼                                                  │
│  ┌───────────────┐                                          │
│  │ 3. 隐私脱敏     │  ← 手机号、身份证、银行卡、地址自动脱敏     │
│  │    (正则+NER)  │     确保不泄露用户隐私信息                 │
│  └───────┬───────┘                                          │
│          │ 通过                                              │
│          ▼                                                  │
│  ┌───────────────┐                                          │
│  │ 4. 一致性校验   │  ← 回复内容与知识库/政策是否矛盾            │
│  │    (RAG 验证)  │     避免给出错误的政策解读                  │
│  └───────┬───────┘                                          │
│          │ 通过                                              │
│          ▼                                                  │
│  ┌───────────────┐                                          │
│  │ 5. 语气风格检查 │  ← 是否友好、专业、符合品牌调性             │
│  │    (LLM Judge) │     避免冷冰冰或过于随意的回复              │
│  └───────┬───────┘                                          │
│          │ 通过                                              │
│          ▼                                                  │
│     ✅ 放行 → 发送给用户                                      │
│     ❌ 拦截 → 重写 or 转人工                                   │
└─────────────────────────────────────────────────────────────┘
```

```java
@Service
@Slf4j
public class ComplianceChecker {

    @Autowired
    private SensitiveWordFilter sensitiveFilter;
    @Autowired
    private CommitmentDetector commitmentDetector;
    @Autowired
    private PrivacyMasker privacyMasker;
    @Autowired
    private ConsistencyChecker consistencyChecker;
    @Autowired
    private ToneChecker toneChecker;

    /**
     * 合规审查主流程 — 5 项检查并行执行
     */
    public ComplianceResult check(String reply, ComplianceContext context) {
        CompletableFuture<CheckResult> f1 = CompletableFuture.supplyAsync(
                () -> sensitiveFilter.check(reply));
        CompletableFuture<CheckResult> f2 = CompletableFuture.supplyAsync(
                () -> commitmentDetector.check(reply));
        CompletableFuture<CheckResult> f3 = CompletableFuture.supplyAsync(
                () -> privacyMasker.check(reply));
        CompletableFuture<CheckResult> f4 = CompletableFuture.supplyAsync(
                () -> consistencyChecker.check(reply, context.getRagChunks()));
        CompletableFuture<CheckResult> f5 = CompletableFuture.supplyAsync(
                () -> toneChecker.check(reply, context.getBrandTone()));

        CompletableFuture.allOf(f1, f2, f3, f4, f5).join();

        List<CheckResult> violations = Stream.of(f1, f2, f3, f4, f5)
                .map(CompletableFuture::join)
                .filter(r -> !r.isPassed())
                .collect(Collectors.toList());

        if (!violations.isEmpty()) {
            // 尝试自动修复
            String fixed = autoFix(reply, violations);
            if (fixed != null) {
                return ComplianceResult.passed(fixed, true);
            }
            // 无法修复 → 转人工
            return ComplianceResult.rejected(violations, "human_handoff");
        }

        return ComplianceResult.passed(reply, false);
    }

    /**
     * 自动修复：敏感词替换、隐私脱敏、语气调整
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
                case TONE_ISSUE:
                    fixed = toneChecker.adjust(fixed, violation);
                    break;
                default:
                    return null; // 无法自动修复
            }
        }
        return fixed;
    }
}
```

**各子模块实现：**

```java
// 1. 敏感词过滤 — DFA 算法
@Service
public class SensitiveWordFilter {

    private final Automaton automaton; // Aho-Corasick 自动机

    public SensitiveWordFilter(SensitiveWordConfig config) {
        this.automaton = new Automaton();
        for (String word : config.getWords()) {
            automaton.addWord(word);
        }
        automaton.buildFailurePointers();
    }

    public CheckResult check(String text) {
        List<String> found = automaton.findWords(text);
        if (found.isEmpty()) {
            return CheckResult.passed();
        }
        return CheckResult.failed(CheckType.SENSITIVE_WORD, "包含敏感词: " + found);
    }

    public String replace(String text) {
        return automaton.replaceWords(text, "***");
    }
}

// 2. 承诺检测 — 规则 + LLM
@Service
public class CommitmentDetector {

    private static final List<String> COMMITMENT_KEYWORDS = List.of(
        "保证", "一定", "肯定", "绝对", "百分之百", "包退", "包换"
    );

    public CheckResult check(String text) {
        // 规则检测
        for (String keyword : COMMITMENT_KEYWORDS) {
            if (text.contains(keyword)) {
                return CheckResult.failed(CheckType.COMMITMENT,
                    "包含过度承诺词汇: " + keyword);
            }
        }
        return CheckResult.passed();
    }
}

// 3. 隐私脱敏
@Service
public class PrivacyMasker {

    private static final Pattern PHONE_PATTERN = Pattern.compile("1[3-9]\\d{9}");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("\\d{17}[\\dXx]");
    private static final Pattern BANK_CARD_PATTERN = Pattern.compile("\\d{16,19}");

    public CheckResult check(String text) {
        if (PHONE_PATTERN.matcher(text).find() ||
            ID_CARD_PATTERN.matcher(text).find() ||
            BANK_CARD_PATTERN.matcher(text).find()) {
            return CheckResult.failed(CheckType.PRIVACY_LEAK, "包含隐私信息");
        }
        return CheckResult.passed();
    }

    public String mask(String text) {
        text = PHONE_PATTERN.matcher(text).replaceAll(m -> {
            String phone = m.group();
            return phone.substring(0, 3) + "****" + phone.substring(7);
        });
        text = ID_CARD_PATTERN.matcher(text).replaceAll(m -> {
            String id = m.group();
            return id.substring(0, 6) + "********" + id.substring(14);
        });
        text = BANK_CARD_PATTERN.matcher(text).replaceAll(m -> {
            String card = m.group();
            return "****" + card.substring(card.length() - 4);
        });
        return text;
    }
}

// 4. 一致性校验 — 对比 RAG chunks
@Service
public class ConsistencyChecker {

    @Autowired
    private LlmClient llmClient;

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

        String result = llmClient.chat(prompt);
        if (result.contains("PASS")) {
            return CheckResult.passed();
        }
        return CheckResult.failed(CheckType.INCONSISTENCY, result);
    }
}

// 5. 语气风格检查 — LLM Judge
@Service
public class ToneChecker {

    @Autowired
    private LlmClient llmClient;

    public CheckResult check(String reply, String brandTone) {
        String prompt = String.format(
            "请判断以下客服回复的语气是否符合品牌调性。\n\n" +
            "【品牌调性要求】\n%s\n\n" +
            "【客服回复】\n%s\n\n" +
            "如果符合回复 PASS，如果不符合说明问题。",
            brandTone != null ? brandTone : "友好、专业、有耐心",
            reply
        );

        String result = llmClient.chat(prompt);
        if (result.contains("PASS")) {
            return CheckResult.passed();
        }
        return CheckResult.failed(CheckType.TONE_ISSUE, result);
    }
}
```

---

### 4.5 LLM 层 (LLM Layer)

```java
/**
 * LLM 客户端抽象 — 支持多模型切换
 */
public interface LlmClient {

    /**
     * 普通对话
     */
    String chat(String prompt);

    /**
     * 带系统提示的对话
     */
    String chat(String systemPrompt, String userMessage);

    /**
     * 多轮对话
     */
    String chat(List<ChatMessage> messages);

    /**
     * Function Calling — 意图识别 / 工具选择
     */
    IntentResult classify(String message, List<ChatMessage> context, List<ToolDefinition> tools);

    /**
     * 流式对话（可选）
     */
    Flux<String> chatStream(List<ChatMessage> messages);
}

/**
 * Claude 实现
 */
@Service
@ConditionalOnProperty(name = "llm.provider", havingValue = "claude")
public class ClaudeClient implements LlmClient {

    @Value("${llm.claude.api-key}")
    private String apiKey;

    @Value("${llm.claude.model:claude-sonnet-4-20250514}")
    private String model;

    @Override
    public String chat(List<ChatMessage> messages) {
        // 调用 Claude API
        // ...
    }

    @Override
    public IntentResult classify(String message, List<ChatMessage> context, List<ToolDefinition> tools) {
        // 使用 Claude Function Calling 进行意图分类
        // ...
    }
}

/**
 * 通义千问实现
 */
@Service
@ConditionalOnProperty(name = "llm.provider", havingValue = "qwen")
public class QwenClient implements LlmClient {
    // 实现通义千问 API 调用
}
```

**Prompt 模板管理：**

```java
@Service
public class PromptTemplateManager {

    private final Map<String, PromptTemplate> templates = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        // 加载内置模板
        register("system", "你是{brand}的专业客服助手。{tone_guidelines}");
        register("intent_classify", "请分析以下用户消息的意图...");
        register("rag_qa", "根据以下参考资料回答用户问题...");
        register("compliance_check", "请判断以下回复是否合规...");
    }

    public void register(String name, String template) {
        templates.put(name, new PromptTemplate(template));
    }

    public String render(String name, Map<String, Object> variables) {
        PromptTemplate template = templates.get(name);
        if (template == null) {
            throw new IllegalArgumentException("Template not found: " + name);
        }
        return template.render(variables);
    }
}
```

---

### 4.6 Agent 编排器 (Agent Orchestrator) — 核心

```java
/**
 * Agent 编排器 — 串联所有模块，完成端到端流程
 *
 * 流程：消息 → 意图识别 → 记忆加载 → RAG 检索 → 工具调用 → LLM 生成 → 合规审查 → 回复
 */
@Service
@Slf4j
public class AgentOrchestrator {

    @Autowired
    private IntentRecognizer intentRecognizer;
    @Autowired
    private SessionContextManager sessionContext;
    @Autowired
    private RAGRetriever ragRetriever;
    @Autowired
    private ComplianceChecker complianceChecker;
    @Autowired
    private LlmClient llmClient;
    @Autowired
    private PromptTemplateManager promptManager;
    @Autowired
    private AuditLogger auditLogger;

    /**
     * 处理用户消息 — 主入口
     */
    public AgentResponse process(String sessionId, String userMessage) {
        long startTime = System.currentTimeMillis();

        // Step 1: 加载会话上下文
        ConversationContext context = sessionContext.loadContext(sessionId, 10);

        // Step 2: 意图识别
        long intentStart = System.currentTimeMillis();
        IntentResult intent = intentRecognizer.recognize(userMessage, context.getRecentMessages());
        auditLogger.logIntent(sessionId, null, intent, System.currentTimeMillis() - intentStart);
        log.info("意图识别: intent={}, confidence={}, entities={}",
                intent.getIntent(), intent.getConfidence(), intent.getEntities());

        // Step 3: 根据意图决策记忆检索策略
        RetrievalStrategy strategy = decideRetrievalStrategy(intent);

        // Step 4: RAG 检索（如果需要）
        List<Chunk> ragChunks = Collections.emptyList();
        if (strategy.needRag()) {
            long ragStart = System.currentTimeMillis();
            ragChunks = ragRetriever.retrieve(userMessage, strategy.getFilters(), 5);
            auditLogger.logRetrieval(sessionId, null, ragChunks, System.currentTimeMillis() - ragStart);
            log.info("RAG 检索: {} chunks retrieved", ragChunks.size());
        }

        // Step 5: LLM 生成回复（含工具调用）
        long llmStart = System.currentTimeMillis();
        List<ToolCallRecord> toolCalls = new ArrayList<>();
        String draftReply = generateReply(context, intent, ragChunks, userMessage, toolCalls);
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
            // 合规不通过 → 转人工
            finalReply = "您的问题我需要转接人工客服为您处理，请稍等...";
        }

        // Step 7: 保存会话
        sessionContext.saveTurn(sessionId, userMessage, finalReply, intent, toolCalls);

        return AgentResponse.builder()
                .reply(finalReply)
                .intent(intent)
                .ragChunks(ragChunks)
                .toolCalls(toolCalls)
                .complianceResult(compliance)
                .latencyMs(System.currentTimeMillis() - startTime)
                .build();
    }

    /**
     * 根据意图决定检索策略
     */
    private RetrievalStrategy decideRetrievalStrategy(IntentResult intent) {
        switch (intent.getIntent()) {
            case "PRODUCT咨询":
            case "FAQ":
                return RetrievalStrategy.rag("knowledge_base");
            case "ORDER_QUERY":
            case "ORDER_REFUND":
                return RetrievalStrategy.tool("order");
            case "TICKET_CREATE":
            case "TICKET_QUERY":
                return RetrievalStrategy.tool("ticket");
            case "COMPLAINT":
                return RetrievalStrategy.ragAndTool("knowledge_base", "ticket");
            case "CHITCHAT":
                return RetrievalStrategy.direct();
            default:
                return RetrievalStrategy.rag("knowledge_base");
        }
    }

    /**
     * LLM 生成回复（含 Function Calling 工具调用）
     */
    private String generateReply(ConversationContext context, IntentResult intent,
                                  List<Chunk> ragChunks, String userMessage,
                                  List<ToolCallRecord> toolCalls) {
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

        // 构建消息列表
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(systemMessage(systemPrompt));
        messages.addAll(context.getRecentMessages());
        if (contextBuilder.length() > 0) {
            messages.add(systemMessage(contextBuilder.toString()));
        }
        messages.add(userMessage(userMessage));

        // 调用 LLM
        return llmClient.chat(messages);
    }
}

@Data
@Builder
public class AgentResponse {
    private String reply;
    private IntentResult intent;
    private List<Chunk> ragChunks;
    private List<ToolCallRecord> toolCalls;
    private ComplianceResult complianceResult;
    private long latencyMs;
}
```

---

## 五、完整请求处理流程

```
用户: "我的订单 ORD20260709001 为什么还没发货？"
  │
  ▼
┌──── Step 1: 意图识别 ────┐
│ 规则匹配: "为什么还没发货"  │
│ → 意图: ORDER_QUERY       │
│ → 实体: order_id=ORD...   │
│ → 置信度: 0.95            │
└──────────┬───────────────┘
           │
           ▼
┌──── Step 2: 会话上下文加载 ────┐
│ SessionStore 获取最近 5 轮对话  │
└──────────┬────────────────────┘
           │
           ▼
┌──── Step 3: RAG 检索 ────┐
│ 查询: "发货时间 政策"       │
│ → 多路召回 Top-5 chunks   │
│ → 包含: 发货时效政策文档    │
└──────────┬───────────────┘
           │
           ▼
┌──── Step 4: MCP 工具调用 ────┐
│ 调用: order.detail(ORD...)   │
│ 返回: {status: "paid",       │
│   pay_time: "2026-07-08",    │
│   estimated_ship: "07-10"}   │
└──────────┬───────────────────┘
           │
           ▼
┌──── Step 5: LLM 生成回复 ────┐
│ System: 你是专业客服...       │
│ Context: [RAG chunks]       │
│ Tool Result: [订单详情]       │
│ History: [最近5轮对话]       │
│ → 生成回复草稿               │
└──────────┬───────────────────┘
           │
           ▼
┌──── Step 6: 合规审查 ────┐
│ ✅ 敏感词: 通过            │
│ ✅ 承诺检测: 通过          │
│ ✅ 隐私脱敏: 通过          │
│ ✅ 一致性: 通过            │
│ ✅ 语气: 通过              │
└──────────┬───────────────┘
           │
           ▼
┌──── Step 7: 返回结果 ────┐
│ 1. 返回 AgentResponse     │
│ 2. 保存会话到 SessionStore│
│ 3. 记录审计日志           │
└──────────────────────────┘

最终回复:
"亲，您的订单 ORD20260709001 已于 7月8日完成付款，
目前正在仓库备货中，预计 7月10日 前发出。
发货后会第一时间通知您物流单号，请耐心等待哦~ 😊"
```

---

## 六、技术选型

| 模块 | 技术选型 | 说明 |
|------|---------|------|
| **语言** | Java 17+ (Spring Boot 3.x) | 企业级生态成熟 |
| **LLM** | Claude / GPT-4 / Qwen | 支持多模型切换 |
| **向量数据库** | Milvus | 高性能向量检索 |
| **Embedding** | BGE-M3 / text-embedding-3 | 中文向量模型 |
| **Reranker** | BGE-Reranker-v2 | 交叉编码器精排 |
| **MCP SDK** | spring-ai-mcp-server | Spring AI 官方 MCP 实现 |
| **敏感词** | DFA + Hutool-ahocorasick | 高性能多模式匹配 |
| **知识图谱** | Neo4j (可选) | 商品关系、问题分类树 |

---

## 七、项目目录结构

```
AutoChat/
├── pom.xml                              # Maven 父 POM
├── docs/                                # 文档
│   ├── architecture-design.md           # 本文档
│   └── execution-plan.md                # 执行计划
│
├── auto-chat-common/                    # 公共模块
│   ├── pom.xml
│   └── src/main/java/com/autochat/common/
│       ├── model/                       # 公共数据模型
│       │   ├── ChatMessage.java
│       │   ├── IntentResult.java
│       │   ├── ComplianceResult.java
│       │   ├── AgentResponse.java
│       │   └── Chunk.java
│       ├── enums/                       # 枚举
│       │   ├── IntentType.java
│       │   ├── SessionStatus.java
│       │   └── MessageRole.java
│       ├── exception/                   # 全局异常
│       │   └── BizException.java
│       ├── store/                       # 存储接口
│       │   ├── SessionStore.java
│       │   └── AuditLogger.java
│       └── util/                        # 工具类
│           ├── JsonUtils.java
│           └── IdGenerator.java
│
├── auto-chat-agent/                     # Agent 核心编排
│   ├── pom.xml
│   └── src/main/java/com/autochat/agent/
│       ├── orchestrator/                # 编排器
│       │   └── AgentOrchestrator.java   # 主编排入口
│       ├── prompt/                      # Prompt 模板
│       │   └── PromptTemplateManager.java
│       └── llm/                         # LLM 调用
│           ├── LlmClient.java          # 接口
│           ├── ClaudeClient.java        # Claude 实现
│           └── QwenClient.java          # 通义千问实现
│
├── auto-chat-intent/                    # 意图识别
│   ├── pom.xml
│   └── src/main/java/com/autochat/intent/
│       ├── IntentRecognizer.java        # 意图识别引擎
│       ├── RuleEngine.java              # 规则匹配引擎
│       ├── rule/                        # 规则定义
│       │   ├── IntentRule.java
│       │   └── RuleMatcher.java
│       └── config/                      # 规则配置
│           └── RuleConfig.java
│
├── auto-chat-memory/                    # 记忆系统
│   ├── pom.xml
│   └── src/main/java/com/autochat/memory/
│       ├── context/                     # 会话上下文管理
│       │   └── SessionContextManager.java
│       └── rag/                         # RAG 长期记忆
│           ├── chunking/                # 切片策略
│           │   ├── ChunkingStrategy.java
│           │   └── RecursiveChunker.java
│           ├── embedder/                # Embedding
│           │   ├── EmbeddingService.java
│           │   └── EmbeddingClient.java # 接口
│           ├── retriever/               # 多路召回
│           │   ├── RAGRetriever.java
│           │   ├── VectorRetriever.java  # 接口
│           │   ├── KeywordRetriever.java # 接口
│           │   └── KnowledgeGraphRetriever.java # 接口
│           ├── reranker/                # 精排
│           │   └── CrossEncoderReranker.java
│           └── knowledge/               # 知识库管理
│               └── KnowledgeBaseService.java
│
├── auto-chat-tools/                     # MCP 工具层
│   ├── pom.xml
│   └── src/main/java/com/autochat/tools/
│       ├── McpServerConfig.java         # MCP Server 注册
│       ├── order/                       # 订单工具
│       │   ├── OrderTools.java
│       │   └── OrderApiClient.java      # 接口
│       ├── ticket/                      # 工单工具
│       │   ├── TicketTools.java
│       │   └── TicketApiClient.java     # 接口
│       └── product/                     # 商品工具
│           ├── ProductTools.java
│           └── ProductApiClient.java    # 接口
│
└── auto-chat-compliance/                # 合规审查
    ├── pom.xml
    └── src/main/java/com/autochat/compliance/
        ├── ComplianceChecker.java       # 合规主引擎
        ├── filter/                      # 敏感词
        │   └── SensitiveWordFilter.java
        ├── detector/                    # 承诺检测
        │   └── CommitmentDetector.java
        ├── masker/                      # 隐私脱敏
        │   └── PrivacyMasker.java
        ├── consistency/                 # 一致性校验
        │   └── ConsistencyChecker.java
        └── tone/                        # 语气检查
            └── ToneChecker.java
```

---

## 八、里程碑规划

| 阶段 | 内容 | 周期 |
|------|------|------|
| **Phase 1-A — 基础设施** | P0 骨架搭建 + P1 记忆系统+RAG | 第1~3周 |
| **Phase 1-B — 智能层** | P2 意图识别+MCP工具 + P3 合规审查 | 第3~5周 |
| **Phase 2 — 集成联调** | P4 Agent 编排器 + 端到端联调 + Prompt 调优 + 回归测试 | 第6周 |

**总计约 6 周**
