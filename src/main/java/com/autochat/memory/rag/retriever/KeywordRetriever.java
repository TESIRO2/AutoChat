package com.autochat.memory.rag.retriever;

import com.autochat.common.model.Chunk;

import java.util.List;
import java.util.Map;

/**
 * 关键词召回抽象 — 支持 BM25 / Elasticsearch 等
 */
public interface KeywordRetriever {

    List<Chunk> search(String query, Map<String, Object> filters, int topK);
}
