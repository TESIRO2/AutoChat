package com.autochat.memory.rag.reranker;

import com.autochat.common.model.Chunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 交叉编码器精排 — 默认实现（基于简单相似度排序）
 * 生产环境可替换为 BGE-Reranker-v2 等模型
 */
@Slf4j
@Component
public class CrossEncoderReranker {

    public List<Chunk> rerank(String query, List<Chunk> chunks, int topK) {
        if (chunks == null || chunks.isEmpty()) return List.of();

        List<Chunk> ranked = chunks.stream()
                .sorted(Comparator.comparingDouble(Chunk::getScore).reversed())
                .limit(topK)
                .collect(Collectors.toList());

        log.debug("精排完成: 输入={}, 输出={}", chunks.size(), ranked.size());
        return ranked;
    }
}
