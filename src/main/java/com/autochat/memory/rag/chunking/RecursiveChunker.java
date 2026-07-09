package com.autochat.memory.rag.chunking;

import com.autochat.common.model.Chunk;
import com.autochat.common.util.IdGenerator;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 递归切片器
 */
@Slf4j
@Component
public class RecursiveChunker {

    public List<Chunk> chunk(String text, ChunkingStrategy strategy) {
        if (text == null || text.isBlank()) return List.of();

        List<String> separators = strategy.getSeparators() != null
                ? Arrays.asList(strategy.getSeparators())
                : List.of("\n\n", "\n", "。", "，");

        return recursiveSplit(text, separators, strategy.getChunkSize(), strategy.getOverlap());
    }

    private List<Chunk> recursiveSplit(String text, List<String> separators, int chunkSize, int overlap) {
        if (text.length() <= chunkSize) {
            return List.of(createChunk(text));
        }

        String separator = separators.isEmpty() ? "" : separators.get(0);
        List<String> splits = splitBySeparator(text, separator);
        List<Chunk> chunks = new ArrayList<>();
        StringBuilder buffer = new StringBuilder();

        for (String split : splits) {
            if (buffer.length() + split.length() > chunkSize && buffer.length() > 0) {
                chunks.add(createChunk(buffer.toString().trim()));
                String trimmed = buffer.toString();
                buffer = new StringBuilder(trimmed.substring(Math.max(0, trimmed.length() - overlap)));
            }
            buffer.append(split).append(separator);
        }
        if (buffer.length() > 0) {
            chunks.add(createChunk(buffer.toString().trim()));
        }

        log.debug("切片完成: 原文长度={}, 切片数={}", text.length(), chunks.size());
        return chunks;
    }

    private List<String> splitBySeparator(String text, String separator) {
        if (separator.isEmpty()) {
            List<String> result = new ArrayList<>();
            for (char c : text.toCharArray()) result.add(String.valueOf(c));
            return result;
        }
        return Arrays.asList(text.split(java.util.regex.Pattern.quote(separator), -1));
    }

    private Chunk createChunk(String content) {
        return Chunk.builder().id(IdGenerator.uuid()).content(content).build();
    }
}
