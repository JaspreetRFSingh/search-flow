package com.searchflow.ingestion.controller;

import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.Document;
import com.searchflow.ingestion.service.DocumentIngestionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/ingest")
@RequiredArgsConstructor
public class IngestionController {

    private final DocumentIngestionService ingestionService;

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> ingestDocument(@Valid @RequestBody Document document) {
        log.info("Ingesting document: tenantId={}, title={}", document.getTenantId(), document.getTitle());

        Document ingested = ingestionService.ingestDocument(document);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "status", "accepted",
                "documentId", ingested.getId(),
                "message", "Document queued for ingestion"
        ));
    }

    @PostMapping(value = "/file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> ingestFile(
            @RequestPart("file") MultipartFile file,
            @RequestParam("tenantId") String tenantId,
            @RequestParam(required = false) Map<String, String> metadata) {

        log.info("Ingesting file: name={}, size={}, tenantId={}",
                file.getOriginalFilename(), file.getSize(), tenantId);

        if (file.isEmpty()) {
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.INVALID_DOCUMENT,
                    "Uploaded file is empty");
        }

        Document ingested = ingestionService.ingestFile(file, tenantId, metadata);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "status", "accepted",
                "documentId", ingested.getId(),
                "fileName", file.getOriginalFilename(),
                "message", "File queued for ingestion and parsing"
        ));
    }

    @PostMapping(value = "/batch")
    public ResponseEntity<Map<String, Object>> ingestBatch(@Valid @RequestBody List<Document> documents) {
        log.info("Ingesting batch of {} documents", documents.size());

        if (documents.isEmpty()) {
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.INVALID_DOCUMENT,
                    "Batch cannot be empty");
        }

        if (documents.size() > 1000) {
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.INVALID_DOCUMENT,
                    "Batch size exceeds maximum of 1000 documents");
        }

        List<Document> ingested = ingestionService.ingestBatch(documents);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "status", "accepted",
                "documentCount", ingested.size(),
                "documentIds", ingested.stream().map(Document::getId).toList(),
                "message", "Batch queued for ingestion"
        ));
    }
}
