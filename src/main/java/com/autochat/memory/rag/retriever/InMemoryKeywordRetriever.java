package com.autochat.memory.rag.retriever;

import com.autochat.common.model.Chunk;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 内存版关键词检索 — 开发/测试用，生产环境替换为 Elasticsearch BM25
 */
@Slf4j
@Component
@ConditionalOnMissingBean(KeywordRetriever.class)
public class InMemoryKeywordRetriever implements KeywordRetriever {

    private final Map<String, List<Chunk>> index = new ConcurrentHashMap<>();

    @Override
    public List<Chunk> search(String query, Map<String, Object> filters, int topK) {
        String[] keywords = query.toLowerCase().split("\\s+");

        return index.values().stream()
                .flatMap(Collection::stream)
                .map(chunk -> {
                    String content = chunk.getContent().toLowerCase();
                    long matches = Arrays.stream(keywords)
                            .filter(content::contains)
                            .count();
                    double score = matches > 0 ? (double) matches / keywords.length : 0;
                    return Chunk.builder()
                            .id(chunk.getId()).documentId(chunk.getDocumentId())
                            .content(chunk.getContent()).score(score)
                            .metadata(chunk.getMetadata())
                            .build();
                })
                .filter(c -> c.getScore() > 0)
                .sorted(Comparator.comparingDouble(Chunk::getScore).reversed())
                .limit(topK)
                .collect(Collectors.toList());
    }

    /**
     * 添加文档到索引（供 KnowledgeBaseService 调用）
     */
    public void index(String collection, List<Chunk> chunks) {
        index.computeIfAbsent(collection, k -> new ArrayList<>()).addAll(chunks);
        log.debug("关键词索引写入: collection={}, chunks={}", collection, chunks.size());
    }
}
