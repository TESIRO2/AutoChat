# AutoChat Agent — 执行计划

> 基于 architecture-design.md (v0.2)，分两阶段执行：**Phase 1 模块开发** → **Phase 2 集成联调**。

---

## Phase 1 — 模块开发（第1~5周）

> 各模块独立开发、独立验收，按依赖顺序推进。分为两个子阶段：**1-A 基础设施** 和 **1-B 智能层**。

### Phase 1-A — 基础设施（第1~3周）

> 骨架搭建 + 记忆系统 + RAG，为上层智能模块提供基础能力。

#### P0 — 骨架搭建（第1周前半）

| 编号 | 任务 | 产出文件 | 依赖 |
|------|------|---------|------|
| P0-1 | Maven 多模块项目骨架 | `pom.xml` (父) + 6个子模块 `pom.xml` | 无 |
| P0-2 | 公共模型 | `ChatMessage.java`, `IntentResult.java`, `ComplianceResult.java`, `AgentResponse.java`, `Chunk.java` | P0-1 |
| P0-3 | 公共枚举 | `IntentType.java`, `SessionStatus.java`, `MessageRole.java`, `CheckType.java` | P0-1 |
| P0-4 | 存储接口定义 | `SessionStore.java`, `AuditLogger.java` | P0-2 |
| P0-5 | Spring Boot 启动配置 | `application.yml`, `application-dev.yml`, `logback-spring.xml` | P0-1 |
| P0-6 | 工具类 | `JsonUtils.java`, `IdGenerator.java` | P0-1 |

**验收标准：** Maven 构建通过，Spring Boot 能启动，所有接口和模型定义完整。

#### P1 — 记忆系统 + RAG（第1周后半~第3周）

| 编号 | 任务 | 产出文件 | 依赖 |
|------|------|---------|------|
| P1-1 | 会话上下文管理器 | `SessionContextManager.java` | P0-4 |
| P1-2 | 切片策略 | `ChunkingStrategy.java`, `RecursiveChunker.java` | 无 |
| P1-3 | Embedding 接口+服务 | `EmbeddingClient.java` (接口), `EmbeddingService.java` | 无 |
| P1-4 | 向量召回接口 | `VectorRetriever.java` (接口) | P1-3 |
| P1-5 | 关键词召回接口 | `KeywordRetriever.java` (接口) | 无 |
| P1-6 | 知识图谱召回接口（可选） | `KnowledgeGraphRetriever.java` (接口) | 无 |
| P1-7 | 多路召回 + 精排 | `RAGRetriever.java`, `CrossEncoderReranker.java` | P1-4, P1-5, P1-6 |
| P1-8 | 知识库管理 | `KnowledgeBaseService.java` | P1-2, P1-3, P1-4 |

**验收标准：**
- `SessionContextManager` 能正确加载和保存会话上下文
- `RecursiveChunker` 能将文档按策略切片
- `RAGRetriever` 能通过多路召回检索到相关 chunks
- `KnowledgeBaseService` 能完成文档导入（切片 → Embedding → 存储）全流程

**Phase 1-A 总体验收标准：** 骨架搭建完成，记忆系统和 RAG 模块可独立运行和验证，为 Phase 1-B 提供稳定的基础设施。

---

### Phase 1-B — 智能层（第3~5周）

> 意图识别 + MCP 工具 + 合规审查，构建 Agent 的智能决策能力。

#### P2 — 意图识别 + MCP 工具（第3~4周）

| 编号 | 任务 | 产出文件 | 依赖 |
|------|------|---------|------|
| P2-1 | LLM 客户端接口+实现 | `LlmClient.java` (接口), `ClaudeClient.java`, `QwenClient.java` | 无 |
| P2-2 | 规则引擎 | `RuleEngine.java`, `IntentRule.java`, `RuleConfig.java` | 无 |
| P2-3 | 意图识别引擎 | `IntentRecognizer.java` | P2-1, P2-2 |
| P2-4 | MCP 工具 — 订单 | `OrderTools.java`, `OrderApiClient.java` (接口) | 无 |
| P2-5 | MCP 工具 — 工单 | `TicketTools.java`, `TicketApiClient.java` (接口) | 无 |
| P2-6 | MCP 工具 — 商品 | `ProductTools.java`, `ProductApiClient.java` (接口) | 无 |
| P2-7 | MCP Server 配置 | `McpServerConfig.java` | P2-4, P2-5, P2-6 |

**验收标准：**
- 输入"我的快递到哪了"→ 意图识别为 `ORDER_QUERY`，置信度 > 0.8
- 输入"多久能发货"→ 意图识别为 `FAQ`
- MCP 工具能通过 `@Tool` 注解正确注册和调用
- LLM 客户端能正确调用 Claude/Qwen API

#### P3 — 合规审查（第5周）

| 编号 | 任务 | 产出文件 | 依赖 |
|------|------|---------|------|
| P3-1 | 敏感词过滤 | `SensitiveWordFilter.java` (DFA 算法) | 无 |
| P3-2 | 过度承诺检测 | `CommitmentDetector.java` | 无 |
| P3-3 | 隐私脱敏 | `PrivacyMasker.java` (手机号/身份证/银行卡正则) | 无 |
| P3-4 | 一致性校验 | `ConsistencyChecker.java` (对比 RAG chunks) | P1-7, P2-1 |
| P3-5 | 语气风格检查 | `ToneChecker.java` (LLM Judge) | P2-1 |
| P3-6 | 合规主引擎 | `ComplianceChecker.java` (5项并行检查 + 自动修复) | P3-1~P3-5 |

**验收标准：**
- 回复含敏感词 → 自动替换或拦截
- 回复含"保证"、"一定" → 触发承诺检测警告
- 回复含手机号 → 自动脱敏为 `138****1234`
- 合规检查并行执行，延迟 < 200ms

### Phase 1-B 总体验收标准

意图识别、MCP 工具、合规审查各模块独立开发完成，单元测试通过，可独立运行和验证。

### Phase 1 总体验收标准

Phase 1-A + Phase 1-B 全部模块开发完成，单元测试通过，各模块可独立运行和验证。

---

## Phase 2 — 集成联调（第6周）

> 将 Phase 1 的各模块串联为完整的 Agent 端到端流程，调优并回归。

### P4 — Agent 编排 + 联调（第6周）

| 编号 | 任务 | 产出文件 | 依赖 |
|------|------|---------|------|
| P4-1 | Prompt 模板管理 | `PromptTemplateManager.java` | P2-1 |
| P4-2 | Agent 编排器 | `AgentOrchestrator.java` | P1-1, P1-7, P2-3, P2-7, P3-6, P4-1 |
| P4-3 | 端到端联调 | — | P4-2 |
| P4-4 | Prompt 调优 | — | P4-3 |
| P4-5 | 回归测试 | — | P4-3 |

**验收标准：**
- AgentOrchestrator 能串联：意图识别 → 记忆检索 → 工具调用 → LLM 生成 → 合规审查
- 覆盖 9 种意图的端到端流程全部跑通
- 意图识别准确率 ≥ 92%
- 合规拦截率 ≥ 99%
- 端到端延迟 < 3s

---

## 执行顺序依赖图

```
┌─────────────────────── Phase 1-A: 基础设施 ─────────────────────────────────┐
│                                                                             │
│  P0-1 (Maven骨架)                                                           │
│   ├── P0-2 (公共模型)                                                        │
│   │    └── P0-4 (存储接口) ── P1-1 (会话上下文管理器)                          │
│   ├── P0-3 (公共枚举)                                                        │
│   ├── P0-5 (Spring Boot)                                                    │
│   └── P0-6 (工具类)                                                          │
│                                                                             │
│  P1-2 (切片) ──┐                                                            │
│  P1-3 (Embedding) ├── P1-4 (向量召回) ──┐                                    │
│  P1-5 (关键词召回) ────────────────────────┤                                  │
│  P1-6 (知识图谱召回, 可选) ────────────────┤                                  │
│                                            ├── P1-7 (多路召回+精排)           │
│                                            │    └── P1-8 (知识库管理)         │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────── Phase 1-B: 智能层 ───────────────────────────────────┐
│                                                                             │
│  P2-1 (LLM客户端) ──┬── P2-3 (意图识别)                                      │
│                      ├── P3-4 (一致性校验)                                    │
│                      └── P3-5 (语气检查)                                     │
│  P2-2 (规则引擎) ── P2-3 (意图识别)                                           │
│                                                                             │
│  P2-4 (订单工具) ──┐                                                         │
│  P2-5 (工单工具) ──┼── P2-7 (MCP配置)                                        │
│  P2-6 (商品工具) ──┘                                                         │
│                                                                             │
│  P3-1~P3-5 ── P3-6 (合规主引擎)                                              │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
                                    │
                                    ▼
┌───────────────────────────── Phase 2: 集成联调 ─────────────────────────────┐
│                                                                             │
│  P4-1 (Prompt模板) ── P4-2 (Agent编排器)                                     │
│                          │                                                  │
│                          ▼                                                  │
│                    P4-3 (端到端联调)                                          │
│                       ├── P4-4 (Prompt调优)                                  │
│                       └── P4-5 (回归测试)                                    │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```
