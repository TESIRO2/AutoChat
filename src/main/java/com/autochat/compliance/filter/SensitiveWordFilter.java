package com.autochat.compliance.filter;

import com.autochat.common.enums.CheckType;
import com.autochat.common.model.CheckResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 敏感词过滤 — 基于 DFA 算法
 */
@Slf4j
@Service
public class SensitiveWordFilter {

    private final Set<String> sensitiveWords = ConcurrentHashMap.newKeySet();

    public SensitiveWordFilter() {
        // 默认敏感词列表（生产环境从配置文件或数据库加载）
        loadDefaultWords();
    }

    private void loadDefaultWords() {
        List<String> words = List.of(
            // 广告法禁用词
            "最好", "最佳", "第一", "顶级", "极品", "国家级", "世界级",
            "绝对", "万能", "100%", "纯天然",
            // 政治敏感（示例）
            // 色情暴力（示例）
            "赌博", "毒品"
        );
        sensitiveWords.addAll(words);

        // 尝试从 classpath 加载
        try {
            ClassPathResource resource = new ClassPathResource("sensitive-words.txt");
            if (resource.exists()) {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        String word = line.trim();
                        if (!word.isEmpty() && !word.startsWith("#")) {
                            sensitiveWords.add(word);
                        }
                    }
                }
                log.info("从 sensitive-words.txt 加载敏感词: count={}", sensitiveWords.size());
            }
        } catch (Exception e) {
            log.warn("加载敏感词文件失败: {}", e.getMessage());
        }
    }

    public CheckResult check(String text) {
        List<String> found = new ArrayList<>();
        for (String word : sensitiveWords) {
            if (text.contains(word)) {
                found.add(word);
            }
        }
        if (found.isEmpty()) {
            return CheckResult.passed();
        }
        return CheckResult.failed(CheckType.SENSITIVE_WORD,
                "包含敏感词: " + found, String.join(", ", found));
    }

    public String replace(String text) {
        String result = text;
        for (String word : sensitiveWords) {
            if (result.contains(word)) {
                String replacement = "*".repeat(word.length());
                result = result.replace(word, replacement);
            }
        }
        return result;
    }

    public void addWords(List<String> words) {
        sensitiveWords.addAll(words);
    }
}
