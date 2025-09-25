package com.searchflow.ingestion.service;

import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.Document;
import com.searchflow.ingestion.producer.DocumentEventProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentIngestionService {

    private final DocumentEventProducer eventProducer;
    private final DocumentParser documentParser;

    public Document ingestDocument(Document document) {
        log.info("Starting document ingestion: id={}, tenantId={}", document.getId(), document.getTenantId());

        validateDocument(document);
        document.markProcessing();

        if (document.getContent() != null && !document.getContent().isEmpty()) {
            document.setChecksum(computeChecksum(document.getContent()));
        }

        Document saved = document;
        eventProducer.sendDocumentEvent(saved, "document-ingestion");

        log.info("Document ingestion queued: id={}", saved.getId());
        return saved;
    }

    public Document ingestFile(MultipartFile file, String tenantId, Map<String, String> metadata) {
        log.info("Starting file ingestion: name={}, tenantId={}", file.getOriginalFilename(), tenantId);

        Document document = new Document();
        document.setTenantId(tenantId);
        document.setTitle(file.getOriginalFilename());
        document.setContentType(file.getContentType());
        document.setFileSize(file.getSize());
        document.setMetadata(metadata);

        try {
            String content = documentParser.parseContent(file);
            document.setContent(content);
            document.setChecksum(computeChecksum(content));
        } catch (IOException e) {
            log.error("Failed to parse file: {}", file.getOriginalFilename(), e);
            document.markFailed();
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.DOCUMENT_PROCESSING_FAILED,
                    "Failed to parse file: " + file.getOriginalFilename(), e);
        }

        document.markProcessing();
        eventProducer.sendDocumentEvent(document, "document-ingestion");

        log.info("File ingestion queued: id={}, name={}", document.getId(), file.getOriginalFilename());
        return document;
    }

    public List<Document> ingestBatch(List<Document> documents) {
        log.info("Starting batch ingestion: count={}", documents.size());

        List<Document> ingested = new ArrayList<>();
        for (Document document : documents) {
            try {
                Document ingestedDoc = ingestDocument(document);
                ingested.add(ingestedDoc);
            } catch (Exception e) {
                log.error("Failed to ingest document in batch: id={}", document.getId(), e);
                document.markFailed();
                ingested.add(document);
            }
        }

        log.info("Batch ingestion completed: total={}, successful={}",
                documents.size(), ingested.stream().filter(d -> d.getStatus() != Document.DocumentStatus.FAILED).count());

        return ingested;
    }

    private void validateDocument(Document document) {
        if (document.getTenantId() == null || document.getTenantId().isBlank()) {
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.INVALID_DOCUMENT,
                    "tenantId is required");
        }
        if (document.getTitle() == null || document.getTitle().isBlank()) {
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.INVALID_DOCUMENT,
                    "title is required");
        }
    }

    private String computeChecksum(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            log.error("SHA-256 algorithm not available", e);
            return UUID.randomUUID().toString();
        }
    }
}
