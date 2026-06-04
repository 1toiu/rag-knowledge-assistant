package com.resume.rag.document;

import com.resume.rag.common.ApiResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/documents")
public class DocumentController {

    private final DocumentService documentService;

    public DocumentController(DocumentService documentService) {
        this.documentService = documentService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<DocumentUploadResponse> upload(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(documentService.upload(file));
    }

    @GetMapping
    public ApiResponse<java.util.List<DocumentSummaryResponse>> list() {
        return ApiResponse.ok(documentService.list());
    }

    @GetMapping("/{documentId}/chunks")
    public ApiResponse<java.util.List<DocumentChunk>> chunks(@PathVariable String documentId) {
        return ApiResponse.ok(documentService.chunks(documentId));
    }

    @DeleteMapping("/{documentId}")
    public ApiResponse<Void> delete(@PathVariable String documentId) {
        documentService.delete(documentId);
        return ApiResponse.ok(null);
    }
}
