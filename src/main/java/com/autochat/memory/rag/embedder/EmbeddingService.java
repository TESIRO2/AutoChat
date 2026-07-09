package com.autochat.memory.rag.embedder;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Embedding 服务 — 将文本转为向量
 */
@Slf4j
@Service
public class EmbeddingService {

    private final EmbeddingClient embeddingClient;

    public EmbeddingService(EmbeddingClient embeddingClient) {
        this.embeddingClient = embeddingClient;
    }

    public float[] embed(String text) {
        log.debug("Embedding 文本: length={}", text.length());
        return embeddingClient.embed(text);
    }

    public List<float[]> embedBatch(List<String> texts) {
        log.debug("批量 Embedding: count={}", texts.size());
        return embeddingClient.embedBatch(texts);
    }
}
