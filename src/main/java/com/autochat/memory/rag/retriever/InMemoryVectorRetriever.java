package com.autochat.memory.rag.retriever;

import com.autochat.common.model.Chunk;
import com.autochat.memory.rag.embedder.EmbeddingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 内存版向量检索 — 开发/测试用，生产环境替换为 Milvus
 */
@Slf4j
@Component
@ConditionalOnMissingBean(VectorRetriever.class)
public class InMemoryVectorRetriever implements VectorRetriever {

    private final Map<String, List<Chunk>> store = new ConcurrentHashMap<>();
    private final EmbeddingService embeddingService;

    public InMemoryVectorRetriever(EmbeddingService embeddingService) {
        this.embeddingService = embeddingService;
    }

    @Override
    public List<Chunk> search(String query, Map<String, Object> filters, int topK) {
        float[] queryVec = embeddingService.embed(query);
        List<Chunk> allChunks = store.values().stream().flatMap(Collection::stream).toList();

        return allChunks.stream()
                .map(chunk -> {
                    double score = cosineSimilarity(queryVec, chunk.getEmbedding());
                    Chunk copy = Chunk.builder()
                            .id(chunk.getId()).documentId(chunk.getDocumentId())
                            .content(chunk.getContent()).embedding(chunk.getEmbedding())
                            .score(score).metadata(chunk.getMetadata())
                            .build();
                    return copy;
                })
                .sorted(Comparator.comparingDouble(Chunk::getScore).reversed())
                .limit(topK)
                .collect(Collectors.toList());
    }

    @Override
    public void upsert(String collection, List<Chunk> chunks) {
        store.computeIfAbsent(collection, k -> new ArrayList<>()).addAll(chunks);
        log.debug("向量写入: collection={}, chunks={}", collection, chunks.size());
    }

    @Override
    public void delete(String collection, List<String> ids) {
        List<Chunk> list = store.get(collection);
        if (list != null) {
            list.removeIf(c -> ids.contains(c.getId()));
        }
    }

    private double cosineSimilarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) return 0;
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB) + 1e-10);
    }
}
