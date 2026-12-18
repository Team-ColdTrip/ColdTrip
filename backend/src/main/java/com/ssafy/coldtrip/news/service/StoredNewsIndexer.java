package com.ssafy.coldtrip.news.service;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import com.ssafy.coldtrip.ai.service.VectorDocumentIndexer;
import com.ssafy.coldtrip.news.dto.NewsDto;
import com.ssafy.coldtrip.news.mapper.NewsMapper;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** DB 원문은 유지하고 벡터 색인만 별도로 시도해 실패 항목을 다음 실행에서 회복한다. */
@Component
public class StoredNewsIndexer {
    private final NewsMapper mapper;
    private final ObjectProvider<VectorDocumentIndexer> indexers;
    private final Map<String, String> indexedSignatures = new HashMap<>();

    public StoredNewsIndexer(NewsMapper mapper, ObjectProvider<VectorDocumentIndexer> indexers) {
        this.mapper = mapper;
        this.indexers = indexers;
    }

    public synchronized IndexSummary indexStored() {
        VectorDocumentIndexer indexer = indexers.getIfAvailable();
        if (indexer == null) {
            return IndexSummary.notAttempted();
        }
        int indexed = 0;
        int failed = 0;
        for (NewsDto.Item item : mapper.findAllForIndex()) {
            String id = documentId(item.id());
            String signature = signature(item);
            if (signature.equals(indexedSignatures.get(id))) {
                continue;
            }
            try {
                indexer.index(id, documentText(item), metadata(item));
                indexedSignatures.put(id, signature);
                indexed += 1;
            } catch (RuntimeException exception) {
                failed += 1;
            }
        }
        return new IndexSummary(indexed, failed);
    }

    static String documentId(long id) {
        return "travel-news:" + id;
    }

    private static String documentText(NewsDto.Item item) {
        return item.title() + "\n출처: " + item.source() + "\n발행: " + item.publishedAt();
    }

    private static Map<String, Object> metadata(NewsDto.Item item) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("type", "news");
        metadata.put("url", item.url());
        metadata.put("source", item.source());
        metadata.put("cityCode", item.cityCode() == null ? "" : item.cityCode());
        metadata.put("publishedAt", item.publishedAt().toString());
        return metadata;
    }

    private static String signature(NewsDto.Item item) {
        return String.join("\n",
                String.valueOf(item.title()),
                String.valueOf(item.source()),
                String.valueOf(item.publishedAt()),
                String.valueOf(item.url()),
                String.valueOf(item.cityCode()));
    }

    public record IndexSummary(int indexed, int failed, boolean attempted) {
        public IndexSummary(int indexed, int failed) {
            this(indexed, failed, true);
        }

        static IndexSummary notAttempted() {
            return new IndexSummary(0, 0, false);
        }
    }
}
