package com.autochat.memory.rag.chunking;

import lombok.Getter;

/**
 * 切片策略枚举
 */
@Getter
public enum ChunkingStrategy {

    /** 固定窗口切片 — 适合 FAQ / 政策文档 */
    FIXED_WINDOW(512, 64, 0, null),

    /** 语义切片 — 适合商品描述 / 长文档 */
    SEMANTIC(0, 0, 0.85, null),

    /** 按段落/标题切片 — 适合结构化文档 */
    STRUCTURED(0, 0, 0, null),

    /** 滑动窗口 + 递归分割 */
    RECURSIVE(512, 0, 0, new String[]{"\n\n", "\n", "。", "，"});

    private final int chunkSize;
    private final int overlap;
    private final double similarityThreshold;
    private final String[] separators;

    ChunkingStrategy(int chunkSize, int overlap, double similarityThreshold, String[] separators) {
        this.chunkSize = chunkSize;
        this.overlap = overlap;
        this.similarityThreshold = similarityThreshold;
        this.separators = separators;
    }
}
