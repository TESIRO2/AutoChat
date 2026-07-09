package com.autochat.memory.rag.embedder;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Mock Embedding 客户端 — 开发/测试用
 * 使用文本哈希生成伪向量，生产环境替换为 BGE-M3 / text-embedding-3
 */
@Slf4j
@Component
@ConditionalOnMissingBean(EmbeddingClient.class)
public class MockEmbeddingClient implements EmbeddingClient {

    private static final int DIM = 384;

    @Override
    public float[] embed(String text) {
        return textToVector(text);
    }

    @Override
    public List<float[]> embedBatch(List<String> texts) {
        log.debug("Mock embedBatch: count={}", texts.size());
        List<float[]> result = new ArrayList<>();
        for (String text : texts) {
            result.add(textToVector(text));
        }
        return result;
    }

    @Override
    public int dimensions() {
        return DIM;
    }

    /**
     * 基于文本哈希生成伪向量（确定性，相同文本产生相同向量）
     */
    private float[] textToVector(String text) {
        float[] vector = new float[DIM];
        Random random = new Random(text.hashCode());
        for (int i = 0; i < DIM; i++) {
            vector[i] = (float) (random.nextGaussian() * 0.1);
        }
        // 归一化
        double norm = 0;
        for (float v : vector) norm += v * v;
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < DIM; i++) vector[i] /= norm;
        }
        return vector;
    }
}
