# AutoChat Agent

> 电商智能客服 Agent 核心引擎 — 基于大模型的智能对话系统

[![Java](https://img.shields.io/badge/Java-17+-orange.svg)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3-green.svg)](https://spring.io/projects/spring-boot)
[![Spring AI](https://img.shields.io/badge/Spring%20AI-1.0.0-blue.svg)](https://docs.spring.io/spring-ai/reference/)
[![License](https://img.shields.io/badge/License-Apache%202.0-red.svg)](LICENSE)

---

## 项目简介

AutoChat Agent 是一个面向电商场景的智能客服 Agent 核心引擎，负责将用户消息转化为合规回复。系统采用模块化设计，涵盖意图识别、记忆检索、工具调用、合规审查等核心能力，通过编排器串联完成端到端的智能对话流程。

### 核心能力

```
用户消息 → 意图识别 → 记忆检索 → 工具调用 → LLM 生成 → 合规审查 → 合规回复
```

---

## 功能特性

### 1. 智能意图识别

- **双通道识别**：规则引擎快速命中 + LLM Function Calling 兜底
- **9 种意图覆盖**：订单查询、退款退货、商品咨询、工单管理、投诉建议等
- **实体提取**：自动提取订单号、商品 ID 等关键实体
- **置信度校验**：低置信度自动转人工，避免误判

### 2. 记忆系统

- **短期记忆**：会话上下文管理，支持多轮对话
- **长期记忆**：RAG 知识库检索，支持商品知识、FAQ、政策文档
- **多路召回**：向量召回 + 关键词召回 + 知识图谱召回（可选）
- **精排重排**：CrossEncoder 精排，提升检索准确率

### 3. MCP 工具调用

- **标准化协议**：基于 MCP (Model Context Protocol) 协议
- **订单服务**：订单查询、退款、物流跟踪
- **工单服务**：工单创建、查询、更新
- **商品服务**：商品搜索、详情、库存查询
- **易于扩展**：通过 `@Tool` 注解快速注册新工具

### 4. 合规审查

5 项并行检查，延迟 < 200ms：

| 检查项 | 说明 | 实现方式 |
|--------|------|----------|
| 敏感词过滤 | 广告法禁用词、政治敏感词 | DFA 算法 |
| 承诺检测 | "保证"、"一定" 等过度承诺 | 规则匹配 |
| 隐私脱敏 | 手机号、身份证、银行卡 | 正则表达式 |
| 一致性校验 | 回复与知识库是否矛盾 | LLM 验证 |
| 语气风格 | 是否友好、专业、符合品牌调性 | LLM Judge |

### 5. Agent 编排

- **流程编排**：串联所有模块完成端到端处理
- **策略决策**：根据意图自动选择检索策略
- **审计日志**：记录每个环节的输入输出和耗时
- **Prompt 管理**：模板化管理，支持动态渲染

---

## 技术栈

| 模块 | 技术选型 | 说明 |
|------|---------|------|
| 语言 | Java 17+ | 企业级生态成熟 |
| 框架 | Spring Boot 3.3 | WebFlux 响应式编程 |
| AI 框架 | Spring AI 1.0.0 | 官方 AI 集成框架 |
| LLM | Claude / GPT / Qwen | 支持多模型切换 |
| 向量数据库 | Milvus 2.4 | 高性能向量检索 |
| Embedding | BGE-M3 / text-embedding-3 | 中文向量模型 |
| 工具库 | Hutool 5.8 | Java 工具集 |
| 构建 | Maven | 依赖管理 |

---

## 项目结构

```
AutoChat/
├── pom.xml                              # Maven 父 POM
├── docs/                                # 文档
│   ├── architecture-design.md           # 架构设计文档
│   └── execution-plan.md                # 执行计划
│
├── auto-chat-common/                    # 公共模块
│   └── src/main/java/com/autochat/common/
│       ├── model/                       # 数据模型
│       ├── enums/                       # 枚举定义
│       ├── store/                       # 存储接口
│       └── util/                        # 工具类
│
├── auto-chat-agent/                     # Agent 核心编排
│   └── src/main/java/com/autochat/agent/
│       ├── orchestrator/                # 编排器
│       ├── prompt/                      # Prompt 模板
│       └── llm/                         # LLM 客户端
│
├── auto-chat-intent/                    # 意图识别
│   └── src/main/java/com/autochat/intent/
│       ├── IntentRecognizer.java        # 意图识别引擎
│       ├── RuleEngine.java              # 规则引擎
│       └── config/                      # 规则配置
│
├── auto-chat-memory/                    # 记忆系统
│   └── src/main/java/com/autochat/memory/
│       ├── context/                     # 会话上下文
│       └── rag/                         # RAG 实现
│           ├── chunking/                # 切片策略
│           ├── embedder/                # Embedding 服务
│           ├── retriever/               # 多路召回
│           ├── reranker/                # 精排重排
│           └── knowledge/               # 知识库管理
│
├── auto-chat-tools/                     # MCP 工具层
│   └── src/main/java/com/autochat/tools/
│       ├── order/                       # 订单工具
│       ├── ticket/                      # 工单工具
│       └── product/                     # 商品工具
│
└── auto-chat-compliance/                # 合规审查
    └── src/main/java/com/autochat/compliance/
        ├── ComplianceChecker.java       # 合规主引擎
        ├── filter/                      # 敏感词过滤
        ├── detector/                    # 承诺检测
        ├── masker/                      # 隐私脱敏
        ├── consistency/                 # 一致性校验
        └── tone/                        # 语气检查
```

---

## 快速开始

### 环境要求

- JDK 17+
- Maven 3.8+
- Milvus 2.4+（向量数据库）

### 构建项目

```bash
# 克隆项目
git clone https://github.com/your-org/auto-chat-agent.git
cd auto-chat-agent

# 编译打包
mvn clean package -DskipTests

# 运行测试
mvn test
```

### 配置说明

在 `application.yml` 中配置：

```yaml
# LLM 配置
llm:
  provider: claude  # 可选: claude / qwen / openai
  claude:
    api-key: ${CLAUDE_API_KEY}
    model: claude-sonnet-4-20250514

# Milvus 配置
milvus:
  host: localhost
  port: 19530

# Embedding 配置
embedding:
  provider: bge-m3
  dimensions: 1024
```

### 启动服务

```bash
java -jar target/auto-chat-agent-1.0.0-SNAPSHOT.jar
```

---

## API 接口

### 处理用户消息

```http
POST /api/chat
Content-Type: application/json

{
  "sessionId": "session_001",
  "message": "我的订单 ORD20260709001 为什么还没发货？"
}
```

**响应示例：**

```json
{
  "reply": "亲，您的订单 ORD20260709001 已于 7月8日完成付款，目前正在仓库备货中，预计 7月10日前发出。发货后会第一时间通知您物流单号，请耐心等待哦~ 😊",
  "intent": {
    "intent": "ORDER_QUERY",
    "confidence": 0.95,
    "entities": {
      "order_id": "ORD20260709001"
    }
  },
  "toolCalls": [
    {
      "tool": "order_detail",
      "params": {"order_id": "ORD20260709001"},
      "result": {...}
    }
  ],
  "complianceResult": {
    "passed": true,
    "checks": [...]
  },
  "latencyMs": 1250
}
```

---

## 核心流程示例

```
用户: "我的订单 ORD20260709001 为什么还没发货？"
    │
    ▼
┌──── 意图识别 ────┐
│ 意图: ORDER_QUERY │
│ 实体: order_id    │
│ 置信度: 0.95      │
└────────┬────────┘
         │
         ▼
┌──── RAG 检索 ────┐
│ 查询发货时效政策   │
│ 返回 Top-5 chunks │
└────────┬────────┘
         │
         ▼
┌──── 工具调用 ──────────┐
│ order.detail(ORD...)   │
│ 返回: {status: "paid"} │
└────────┬───────────────┘
         │
         ▼
┌──── LLM 生成 ────┐
│ 构建 Prompt       │
│ 生成回复草稿      │
└────────┬────────┘
         │
         ▼
┌──── 合规审查 ────┐
│ ✅ 敏感词: 通过   │
│ ✅ 承诺检测: 通过 │
│ ✅ 隐私脱敏: 通过 │
│ ✅ 一致性: 通过   │
│ ✅ 语气: 通过     │
└────────┬────────┘
         │
         ▼
    返回合规回复
```

---

## 扩展指南

### 添加新工具

1. 创建工具类并使用 `@Tool` 注解：

```java
@Component
public class CustomTools {

    @Tool(name = "custom_query", description = "自定义查询")
    public CustomResult customQuery(
            @Param("param1") String param1,
            @Param(value = "param2", required = false) String param2) {
        // 实现逻辑
    }
}
```

2. 在 `McpServerConfig` 中注册工具 Bean

### 添加新意图

1. 在 `IntentType` 枚举中添加新意图
2. 在 `RuleConfig` 中配置匹配规则
3. 在 `AgentOrchestrator.decideRetrievalStrategy()` 中添加策略

### 切换 LLM 模型

修改 `application.yml` 中的 `llm.provider` 配置：

```yaml
llm:
  provider: qwen  # 切换为通义千问
  qwen:
    api-key: ${QWEN_API_KEY}
    model: qwen-max
```

---

## 开发计划

- [x] Phase 1-A：基础设施（骨架搭建 + 记忆系统 + RAG）
- [ ] Phase 1-B：智能层（意图识别 + MCP 工具 + 合规审查）
- [ ] Phase 2：集成联调（Agent 编排 + 端到端联调）

---

## 贡献指南

1. Fork 本仓库
2. 创建特性分支 (`git checkout -b feature/your-feature`)
3. 提交更改 (`git commit -m 'Add some feature'`)
4. 推送到分支 (`git push origin feature/your-feature`)
5. 创建 Pull Request

---

## 许可证

本项目采用 [Apache License 2.0](LICENSE) 许可证。

---

## 联系方式

- 项目地址：https://github.com/your-org/auto-chat-agent
- 问题反馈：https://github.com/your-org/auto-chat-agent/issues
- 邮箱：team@autochat.com

---

**AutoChat Team** © 2026
