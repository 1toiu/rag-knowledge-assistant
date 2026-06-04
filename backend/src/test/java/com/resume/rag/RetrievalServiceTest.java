package com.resume.rag;

import com.resume.rag.document.ChunkService;
import com.resume.rag.document.DocumentRecord;
import com.resume.rag.document.DocumentStore;
import com.resume.rag.retrieval.RetrievalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "app.llm.api-key=")
class RetrievalServiceTest {

    @Autowired
    private DocumentStore documentStore;

    @Autowired
    private ChunkService chunkService;

    @Autowired
    private RetrievalService retrievalService;

    @Test
    void retrieveMatchesChineseQuestionWithoutSpaces() {
        String documentId = UUID.randomUUID().toString();
        String content = "权限控制测试词牌通过 Filter 实现，普通用户不能访问管理员页面。";
        documentStore.save(new DocumentRecord(
                documentId,
                "auth-notes-" + documentId + ".md",
                "md",
                content.getBytes().length,
                content.length(),
                content,
                chunkService.split(documentId, content),
                Instant.now()
        ));

        assertThat(retrievalService.retrieve("权限控制测试词牌"))
                .isNotEmpty()
                .first()
                .extracting("documentId")
                .isEqualTo(documentId);
    }
}
