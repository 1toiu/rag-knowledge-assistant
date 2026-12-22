package com.resume.rag.document;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("txt", "md", "markdown");
    private static final long MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024;
    private static final int PREVIEW_LENGTH = 160;

    private final DocumentStore documentStore;
    private final ChunkService chunkService;

    public DocumentService(DocumentStore documentStore, ChunkService chunkService) {
        this.documentStore = documentStore;
        this.chunkService = chunkService;
    }

    public DocumentUploadResponse upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("上传文件不能为空。");
        }

        String originalFileName = file.getOriginalFilename();
        if (originalFileName == null || originalFileName.isBlank()) {
            throw new IllegalArgumentException("文件名不能为空。");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new IllegalArgumentException("文件大小不能超过 5MB。");
        }

        String extension = extensionOf(originalFileName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new IllegalArgumentException("当前只支持 TXT 和 Markdown 文件。");
        }

        if (documentStore.existsByFileName(originalFileName)) {
            throw new IllegalArgumentException("已存在同名文档，请先删除旧文档或修改文件名后再上传。");
        }

        String content = readText(file);
        if (content.isBlank()) {
            throw new IllegalArgumentException("文件内容不能为空。");
        }

        String documentId = UUID.randomUUID().toString();
        List<DocumentChunk> chunks = chunkService.split(documentId, content);
        DocumentRecord document = new DocumentRecord(
                documentId,
                originalFileName,
                extension,
                file.getSize(),
                content.length(),
                content,
                chunks,
                Instant.now()
        );
        documentStore.save(document);

        log.info(
                "Document parsed: documentId={}, fileName={}, extension={}, sizeBytes={}, charCount={}, chunkCount={}",
                documentId,
                originalFileName,
                extension,
                file.getSize(),
                content.length(),
                chunks.size()
        );

        return new DocumentUploadResponse(
                documentId,
                originalFileName,
                extension,
                file.getSize(),
                content.length(),
                chunks.size(),
                previewOf(content),
                "PARSED"
        );
    }

    public List<DocumentChunk> chunks(String documentId) {
        return documentStore.findChunksByDocumentId(documentId);
    }

    public List<DocumentSummaryResponse> list() {
        return documentStore.findUploadedDocuments().stream()
                .map(document -> new DocumentSummaryResponse(
                        document.id(),
                        document.fileName(),
                        document.extension(),
                        document.sizeBytes(),
                        document.charCount(),
                        document.chunks().size(),
                        previewOf(document.content()),
                        document.uploadedAt(),
                        "PARSED"
                ))
                .toList();
    }

    public void delete(String documentId) {
        boolean deleted = documentStore.deleteById(documentId);
        if (!deleted) {
            throw new IllegalArgumentException("文档不存在，无法删除。");
        }
        log.info("Document deleted: documentId={}", documentId);
    }

    private static String extensionOf(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == fileName.length() - 1) {
            throw new IllegalArgumentException("文件必须包含扩展名。");
        }
        return fileName.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
    }

    private static String readText(MultipartFile file) {
        try {
            return new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalArgumentException("读取文件内容失败。", ex);
        }
    }

    private static String previewOf(String content) {
        String normalized = content.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= PREVIEW_LENGTH) {
            return normalized;
        }
        return normalized.substring(0, PREVIEW_LENGTH) + "...";
    }
}
