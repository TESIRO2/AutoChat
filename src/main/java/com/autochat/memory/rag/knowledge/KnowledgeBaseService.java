package com.autochat.memory.rag.knowledge;

import com.autochat.common.model.Chunk;
import com.autochat.memory.rag.chunking.ChunkingStrategy;
import com.autochat.memory.rag.chunking.RecursiveChunker;
import com.autochat.memory.rag.embedder.EmbeddingService;
import com.autochat.memory.rag.retriever.VectorRetriever;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 知识库管理 — 文档导入、切片、索引
 */
@Slf4j
@Service
public class KnowledgeBaseService {

    private final RecursiveChunker chunker;
    private final EmbeddingService embeddingService;
    private final VectorRetriever vectorRetriever;

    public KnowledgeBaseService(RecursiveChunker chunker,
                                EmbeddingService embeddingService,
                                VectorRetriever vectorRetriever) {
        this.chunker = chunker;
        this.embeddingService = embeddingService;
        this.vectorRetriever = vectorRetriever;
    }

    /**
     * 导入文档到知识库
     * 流程：文档 → 切片 → Embedding → 存入向量数据库
     */
    public ImportResult importDocument(String collection, String documentId,
                                        String content, ChunkingStrategy strategy,
                                        Map<String, Object> metadata) {
        // 1. 切片
        List<Chunk> chunks = chunker.chunk(content, strategy);
        if (chunks.isEmpty()) {
            log.warn("文档切片为空: documentId={}", documentId);
            return new ImportResult(documentId, 0);
        }

        // 2. 批量 Embedding
        List<float[]> embeddings = embeddingService.embedBatch(
            chunks.stream().map(Chunk::getContent).collect(Collectors.toList())
        );

        // 3. 绑定向量到 Chunk
        for (int i = 0; i < chunks.size(); i++) {
            chunks.get(i).setEmbedding(embeddings.get(i));
            chunks.get(i).setDocumentId(documentId);
            chunks.get(i).setMetadata(metadata);
        }

        // 4. 存入向量数据库
        vectorRetriever.upsert(collection, chunks);

        log.info("文档导入完成: documentId={}, chunks={}", documentId, chunks.size());
        return new ImportResult(documentId, chunks.size());
    }

    /**
     * 删除文档
     */
    public void deleteDocument(String collection, String documentId) {
        vectorRetriever.delete(collection, List.of(documentId));
        log.info("文档删除完成: documentId={}", documentId);
    }

    public record ImportResult(String documentId, int chunkCount) {}
}
