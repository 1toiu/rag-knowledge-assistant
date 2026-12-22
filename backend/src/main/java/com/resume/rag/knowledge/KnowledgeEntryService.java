package com.resume.rag.knowledge;

import com.resume.rag.auth.AuthUser;
import com.resume.rag.document.ChunkService;
import com.resume.rag.document.DocumentChunk;
import com.resume.rag.document.DocumentRecord;
import com.resume.rag.document.DocumentStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;

@Service
public class KnowledgeEntryService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeEntryService.class);

    private final KnowledgeEntryStore entryStore;
    private final CategoryStore categoryStore;
    private final TagStore tagStore;
    private final DocumentStore documentStore;
    private final ChunkService chunkService;

    public KnowledgeEntryService(
            KnowledgeEntryStore entryStore,
            CategoryStore categoryStore,
            TagStore tagStore,
            DocumentStore documentStore,
            ChunkService chunkService
    ) {
        this.entryStore = entryStore;
        this.categoryStore = categoryStore;
        this.tagStore = tagStore;
        this.documentStore = documentStore;
        this.chunkService = chunkService;
    }

    public List<KnowledgeEntryResponse> list(String keyword, String categoryId, String tagId) {
        return entryStore.findAll(keyword, categoryId, tagId);
    }

    public KnowledgeEntryResponse getById(String entryId) {
        return entryStore.findById(entryId)
                .orElseThrow(() -> new IllegalArgumentException("知识条目不存在。"));
    }

    @Transactional
    public KnowledgeEntryResponse create(KnowledgeEntryRequest request, AuthUser author) {
        String title = normalizeRequired(request.title(), "知识标题不能为空。");
        String content = normalizeRequired(request.content(), "知识正文不能为空。");
        String categoryId = validateCategoryId(request.categoryId());
        List<String> tagIds = validateTagIds(request.tagIds());

        Instant now = Instant.now();
        String entryId = UUID.randomUUID().toString();
        String documentId = UUID.randomUUID().toString();

        DocumentRecord syncedDoc = buildSearchableDocument(documentId, title, content, now);
        documentStore.save(syncedDoc);

        entryStore.insert(entryId, title, content, categoryId, author.id(), documentId, now);
        entryStore.replaceTags(entryId, tagIds);

        log.info(
                "Knowledge entry created: id={}, title={}, author={}, syncedDocId={}, chunks={}",
                entryId, title, author.username(), documentId, syncedDoc.chunks().size()
        );
        return getById(entryId);
    }

    @Transactional
    public KnowledgeEntryResponse update(String entryId, KnowledgeEntryRequest request) {
        KnowledgeEntryResponse existing = entryStore.findById(entryId)
                .orElseThrow(() -> new IllegalArgumentException("知识条目不存在，无法修改。"));

        String title = normalizeRequired(request.title(), "知识标题不能为空。");
        String content = normalizeRequired(request.content(), "知识正文不能为空。");
        String categoryId = validateCategoryId(request.categoryId());
        List<String> tagIds = validateTagIds(request.tagIds());

        Instant now = Instant.now();
        String documentId = existing.documentId();

        if (documentId != null && documentStore.findById(documentId).isPresent()) {
            DocumentRecord updatedDoc = buildSearchableDocument(documentId, title, content, now);
            documentStore.replaceContentAndChunks(updatedDoc);
        } else {
            documentId = UUID.randomUUID().toString();
            DocumentRecord syncedDoc = buildSearchableDocument(documentId, title, content, now);
            documentStore.save(syncedDoc);
        }

        entryStore.update(entryId, title, content, categoryId, documentId, now);
        entryStore.replaceTags(entryId, tagIds);

        log.info("Knowledge entry updated and chunks synced: id={}, title={}, documentId={}", entryId, title, documentId);
        return getById(entryId);
    }

    @Transactional
    public void delete(String entryId) {
        KnowledgeEntryResponse existing = entryStore.findById(entryId)
                .orElseThrow(() -> new IllegalArgumentException("知识条目不存在，无法删除。"));

        entryStore.deleteById(entryId);

        if (existing.documentId() != null) {
            documentStore.findById(existing.documentId())
                    .filter(doc -> DocumentStore.ENTRY_EXTENSION.equalsIgnoreCase(doc.extension()))
                    .ifPresent(doc -> documentStore.deleteById(doc.id()));
        }
        log.info("Knowledge entry deleted: id={}, title={}", entryId, existing.title());
    }

    private DocumentRecord buildSearchableDocument(String documentId, String title, String content, Instant timestamp) {
        String searchableText = title + "\n\n" + content;
        List<DocumentChunk> chunks = chunkService.split(documentId, searchableText);
        return new DocumentRecord(
                documentId,
                "[知识条目] " + title,
                DocumentStore.ENTRY_EXTENSION,
                searchableText.getBytes(StandardCharsets.UTF_8).length,
                searchableText.length(),
                searchableText,
                chunks,
                timestamp
        );
    }

    private String validateCategoryId(String rawCategoryId) {
        if (rawCategoryId == null || rawCategoryId.isBlank()) {
            return null;
        }
        String categoryId = rawCategoryId.trim();
        if (categoryStore.findById(categoryId).isEmpty()) {
            throw new IllegalArgumentException("所选分类不存在。");
        }
        return categoryId;
    }

    private List<String> validateTagIds(List<String> rawTagIds) {
        if (rawTagIds == null || rawTagIds.isEmpty()) {
            return List.of();
        }
        LinkedHashSet<String> uniqueIds = new LinkedHashSet<>();
        for (String rawId : rawTagIds) {
            if (rawId == null || rawId.isBlank()) {
                continue;
            }
            String tagId = rawId.trim();
            if (tagStore.findById(tagId).isEmpty()) {
                throw new IllegalArgumentException("包含不存在的标签：" + tagId);
            }
            uniqueIds.add(tagId);
        }
        return new ArrayList<>(uniqueIds);
    }

    private static String normalizeRequired(String raw, String message) {
        String value = raw == null ? "" : raw.trim();
        if (value.isEmpty()) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }
}
