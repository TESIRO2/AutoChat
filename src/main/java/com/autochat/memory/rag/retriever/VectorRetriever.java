package com.autochat.memory.rag.retriever;

import com.autochat.common.model.Chunk;

import java.util.List;
import java.util.Map;

/**
 * 向量召回抽象 — 支持 Milvus / Pinecone / Weaviate 等
 */
public interface VectorRetriever {

    List<Chunk> search(String query, Map<String, Object> filters, int topK);
    void upsert(String collection, List<Chunk> chunks);
    void delete(String collection, List<String> ids);
}
