package com.autochat.memory.rag.retriever;

import com.autochat.common.model.Chunk;
import com.autochat.memory.rag.reranker.CrossEncoderReranker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 多路召回检索器 — 向量召回 + 关键词召回 + 知识图谱召回
 */
@Slf4j
@Service
public class RAGRetriever {

    private final VectorRetriever denseRetriever;
    private final KeywordRetriever sparseRetriever;
    private final KnowledgeGraphRetriever kgRetriever;
    private final CrossEncoderReranker reranker;

    public RAGRetriever(VectorRetriever denseRetriever,
                        KeywordRetriever sparseRetriever,
                        CrossEncoderReranker reranker) {
        this(denseRetriever, sparseRetriever, null, reranker);
    }

    public RAGRetriever(VectorRetriever denseRetriever,
                        KeywordRetriever sparseRetriever,
                        KnowledgeGraphRetriever kgRetriever,
                        CrossEncoderReranker reranker) {
        this.denseRetriever = denseRetriever;
        this.sparseRetriever = sparseRetriever;
        this.kgRetriever = kgRetriever;
        this.reranker = reranker;
    }

    /**
     * 多路召回检索
     */
    public List<Chunk> retrieve(String query, Map<String, Object> filters, int topK) {
        CompletableFuture<List<Chunk>> denseFuture = CompletableFuture.supplyAsync(() -> {
            try { return denseRetriever.search(query, filters, 20); }
            catch (Exception e) { log.warn("向量召回失败: {}", e.getMessage()); return List.<Chunk>of(); }
        });

        CompletableFuture<List<Chunk>> sparseFuture = CompletableFuture.supplyAsync(() -> {
            try { return sparseRetriever.search(query, filters, 20); }
            catch (Exception e) { log.warn("关键词召回失败: {}", e.getMessage()); return List.<Chunk>of(); }
        });

        CompletableFuture<List<Chunk>> kgFuture = CompletableFuture.supplyAsync(() -> {
            if (kgRetriever == null) return List.<Chunk>of();
            try { return kgRetriever.search(query, filters, 10); }
            catch (Exception e) { log.warn("知识图谱召回失败: {}", e.getMessage()); return List.<Chunk>of(); }
        });

        CompletableFuture.allOf(denseFuture, sparseFuture, kgFuture).join();

        List<Chunk> merged = mergeAndDedup(denseFuture.join(), sparseFuture.join(), kgFuture.join());

        log.debug("多路召回: dense={}, sparse={}, kg={}, merged={}",
                denseFuture.join().size(), sparseFuture.join().size(),
                kgFuture.join().size(), merged.size());

        return reranker.rerank(query, merged, topK);
    }

    private List<Chunk> mergeAndDedup(List<Chunk>... results) {
        return new ArrayList<>(Arrays.stream(results)
                .flatMap(Collection::stream)
                .collect(Collectors.toMap(Chunk::getId, Function.identity(), (a, b) -> a))
                .values());
    }
}
