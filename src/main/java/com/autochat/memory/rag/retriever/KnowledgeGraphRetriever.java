package com.autochat.memory.rag.retriever;

import com.autochat.common.model.Chunk;

import java.util.List;
import java.util.Map;

/**
 * 知识图谱召回抽象（可选）— 支持 Neo4j 等
 */
public interface KnowledgeGraphRetriever {

    List<Chunk> search(String query, Map<String, Object> filters, int topK);
}
