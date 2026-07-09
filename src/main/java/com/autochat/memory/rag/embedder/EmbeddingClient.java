package com.autochat.memory.rag.embedder;

import java.util.List;

/**
 * Embedding 客户端抽象 — 支持多模型切换
 */
public interface EmbeddingClient {

    float[] embed(String text);
    List<float[]> embedBatch(List<String> texts);
    int dimensions();
}
