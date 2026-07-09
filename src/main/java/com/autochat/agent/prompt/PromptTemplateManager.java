package com.autochat.agent.prompt;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Prompt 模板管理器
 */
@Slf4j
@Service
public class PromptTemplateManager {

    private final Map<String, String> templates = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        // System Prompt
        register("system", """
                你是{brand}的专业客服助手。

                【服务准则】
                {tone_guidelines}

                【能力范围】
                - 查询订单、物流信息
                - 处理退款、退货申请
                - 解答商品咨询（规格、库存、价格）
                - 创建和查询工单
                - 回答常见问题（发货时间、退换货政策等）

                【注意事项】
                - 如果无法确定答案，诚实告知并建议转人工
                - 涉及具体订单信息时，需要用户提供订单号
                - 回复要简洁明了，避免过长
                """);

        // RAG QA Prompt
        register("rag_qa", """
                根据以下参考资料回答用户问题。如果参考资料中没有相关信息，请如实告知。

                【参考资料】
                {context}

                【用户问题】
                {question}

                请直接回答，不要重复问题本身。
                """);

        // Intent classify prompt
        register("intent_classify", """
                请分析以下用户消息的意图，返回 JSON 格式：
                {"intent":"意图编码","confidence":0.95,"entities":{}}

                可选意图：
                - ORDER_QUERY: 订单查询（快递到哪了、发货了吗）
                - ORDER_REFUND: 退款退货（退款、退货、不要了）
                - TICKET_CREATE: 创建工单（投诉、举报）
                - TICKET_QUERY: 工单查询（工单处理了吗）
                - PRODUCT_CONSULT: 商品咨询（有没有、多少钱、什么颜色）
                - FAQ: 常见问题（多久发货、怎么退货）
                - COMPLAINT: 投诉建议（态度差、太差了）
                - CHITCHAT: 闲聊（你好、在吗）
                - UNKNOWN: 无法识别

                用户消息：{message}
                """);

        log.info("Prompt 模板初始化完成，共 {} 个模板", templates.size());
    }

    public void register(String name, String template) {
        templates.put(name, template);
    }

    /**
     * 渲染模板，替换 {key} 占位符
     */
    public String render(String name, Map<String, Object> variables) {
        String template = templates.get(name);
        if (template == null) {
            throw new IllegalArgumentException("Template not found: " + name);
        }
        String result = template;
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}",
                    entry.getValue() != null ? entry.getValue().toString() : "");
        }
        return result;
    }
}
