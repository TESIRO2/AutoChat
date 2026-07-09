package com.autochat.intent.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 意图规则配置
 */
@Data
@Component
@ConfigurationProperties(prefix = "autochat.intent")
public class RuleConfig {

    private double confidenceThreshold = 0.7;
    private List<RuleDefinition> rules = new ArrayList<>(getDefaultRules());

    @Data
    public static class RuleDefinition {
        private String pattern;
        private String intent;
        private int priority = 0;
        private double confidence = 0.95;
        private List<String> entityGroups = new ArrayList<>();
    }

    private static List<RuleDefinition> getDefaultRules() {
        List<RuleDefinition> rules = new ArrayList<>();

        rules.add(rule("(订单|快递|物流|发货|到哪了|到货).*", "ORDER_QUERY", 10, 0.95));
        rules.add(rule("(退款|退货|退钱|不要了).*", "ORDER_REFUND", 10, 0.95));
        rules.add(rule("(投诉|举报|态度差|太差了|差评).*", "COMPLAINT", 10, 0.90));
        rules.add(rule("(工单|处理.*了吗|进度).*", "TICKET_QUERY", 8, 0.85));
        rules.add(rule("(创建工单|开个工单|登记).*", "TICKET_CREATE", 8, 0.85));
        rules.add(rule("(有没有|多少钱|什么颜色|尺寸|规格|库存|有货吗).*", "PRODUCT_CONSULT", 5, 0.80));
        rules.add(rule("(多久|什么时候|怎么|为什么|可以吗|行不行|能不能).*", "FAQ", 3, 0.70));
        rules.add(rule("(你好|hello|hi|嗨|在吗|在不在).*", "CHITCHAT", 1, 0.90));

        return rules;
    }

    private static RuleDefinition rule(String pattern, String intent, int priority, double confidence) {
        RuleDefinition r = new RuleDefinition();
        r.setPattern(pattern);
        r.setIntent(intent);
        r.setPriority(priority);
        r.setConfidence(confidence);
        return r;
    }
}
