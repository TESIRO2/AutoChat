package com.autochat.intent;

import com.autochat.common.model.IntentResult;
import com.autochat.intent.config.RuleConfig;
import com.autochat.intent.rule.IntentRule;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 规则匹配引擎 — 高频意图快速命中
 */
@Slf4j
@Component
public class RuleEngine {

    private final RuleConfig config;
    private List<IntentRule> rules;

    public RuleEngine(RuleConfig config) {
        this.config = config;
    }

    @PostConstruct
    public void init() {
        this.rules = config.getRules().stream()
                .map(r -> new IntentRule(
                        Pattern.compile(r.getPattern()),
                        r.getIntent(),
                        r.getPriority(),
                        r.getConfidence(),
                        r.getEntityGroups()))
                .sorted(Comparator.comparingInt(IntentRule::getPriority).reversed())
                .collect(Collectors.toList());
        log.info("规则引擎初始化完成，共 {} 条规则", rules.size());
    }

    /**
     * 规则匹配：正则 + 关键词
     */
    public IntentResult match(String message) {
        for (IntentRule rule : rules) {
            Matcher matcher = rule.getPattern().matcher(message);
            if (matcher.find()) {
                IntentResult result = IntentResult.builder()
                        .intent(rule.getIntent())
                        .confidence(rule.getConfidence())
                        .entities(extractEntities(matcher, rule))
                        .rawText(message)
                        .build();
                log.debug("规则命中: intent={}, confidence={}", result.getIntent(), result.getConfidence());
                return result;
            }
        }
        return null;
    }

    private Map<String, String> extractEntities(Matcher matcher, IntentRule rule) {
        Map<String, String> entities = new HashMap<>();
        if (rule.getEntityGroups() != null) {
            for (String groupName : rule.getEntityGroups()) {
                try {
                    String value = matcher.group(groupName);
                    if (value != null) entities.put(groupName, value);
                } catch (IllegalArgumentException ignored) {}
            }
        }
        // 尝试提取常见实体
        String text = matcher.group(0);
        // 订单号
        Pattern orderPattern = Pattern.compile("[A-Z]{2,3}\\d{10,20}");
        Matcher orderMatcher = orderPattern.matcher(text);
        if (orderMatcher.find()) {
            entities.put("order_id", orderMatcher.group());
        }
        return entities;
    }
}
