package com.ssafy.coldtrip.ai.service;

import java.util.List;
import java.util.Map;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("ai-live & !portfolio")
public class SimpleVectorDocumentIndexer implements VectorDocumentIndexer {
    private final SimpleVectorStore vectorStore;

    public SimpleVectorDocumentIndexer(SimpleVectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    @Override
    public void index(String id, String text, Map<String, Object> metadata) {
        vectorStore.add(List.of(new Document(id, text, metadata)));
    }
}
