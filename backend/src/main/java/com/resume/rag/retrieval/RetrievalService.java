package com.resume.rag.retrieval;

import com.resume.rag.document.DocumentChunk;
import com.resume.rag.document.DocumentRecord;
import com.resume.rag.document.DocumentStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class RetrievalService {

    private static final Logger log = LoggerFactory.getLogger(RetrievalService.class);
    private static final int DEFAULT_TOP_K = 3;
    private static final Pattern TOKEN_PATTERN = Pattern.compile("[\\p{IsHan}A-Za-z0-9]+");

    private final DocumentStore documentStore;

    public RetrievalService(DocumentStore documentStore) {
        this.documentStore = documentStore;
    }

    public List<RetrievedChunk> retrieve(String question) {
        return retrieve(question, DEFAULT_TOP_K);
    }

    public List<RetrievedChunk> retrieve(String question, int topK) {
        Set<String> terms = tokenize(question);
        if (terms.isEmpty()) {
            return List.of();
        }

        List<RetrievedChunk> matches = new ArrayList<>();
        for (DocumentRecord document : documentStore.findAll()) {
            for (DocumentChunk chunk : document.chunks()) {
                int score = score(chunk.content(), terms);
                if (score > 0) {
                    matches.add(new RetrievedChunk(
                            document.id(),
                            chunk.id(),
                            document.fileName(),
                            chunk.index(),
                            score,
                            chunk.content()
                    ));
                }
            }
        }

        List<RetrievedChunk> results = matches.stream()
                .sorted(Comparator.comparingInt(RetrievedChunk::score).reversed())
                .limit(Math.max(1, topK))
                .toList();
        log.info(
                "Keyword retrieval completed: questionLength={}, topK={}, matchedChunks={}",
                question.length(),
                topK,
                results.size()
        );
        return results;
    }

    private static Set<String> tokenize(String question) {
        Set<String> terms = new LinkedHashSet<>();
        Matcher matcher = TOKEN_PATTERN.matcher(question.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            String token = matcher.group();
            if (token.length() >= 2) {
                terms.add(token);
            }
            if (containsChinese(token) && token.length() > 2) {
                for (int i = 0; i <= token.length() - 2; i++) {
                    terms.add(token.substring(i, i + 2));
                }
            }
        }
        return terms;
    }

    private static boolean containsChinese(String token) {
        for (int i = 0; i < token.length(); i++) {
            if (Character.UnicodeScript.of(token.charAt(i)) == Character.UnicodeScript.HAN) {
                return true;
            }
        }
        return false;
    }

    private static int score(String content, Set<String> terms) {
        String normalized = content.toLowerCase(Locale.ROOT);
        int score = 0;
        for (String term : terms) {
            int index = normalized.indexOf(term);
            while (index >= 0) {
                score++;
                index = normalized.indexOf(term, index + term.length());
            }
        }
        return score;
    }
}
