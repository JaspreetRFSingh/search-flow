package com.searchflow.ingestion.consumer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.searchflow.common.model.Document;
import com.searchflow.search.service.DocumentIndexingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentEventConsumer {

    private final DocumentIndexingService indexingService;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = "${searchflow.kafka.topics.document-indexing:document-indexing}",
            groupId = "${searchflow.kafka.consumer.group-id:search-service-consumer}",
            concurrency = "${searchflow.kafka.consumer.concurrency:3}"
    )
    public void handleDocumentEvent(ConsumerRecord<String, String> record) {
        log.debug("Received document event: partition={}, offset={}, key={}",
                record.partition(), record.offset(), record.key());

        try {
            Document document = objectMapper.readValue(record.value(), Document.class);

            switch (document.getStatus()) {
                case INDEXED, PROCESSING -> {
                    log.info("Indexing document from Kafka event: id={}", document.getId());
                    indexingService.indexDocument(document);
                }
                case DELETED -> {
                    log.info("Deleting document from Kafka event: id={}", document.getId());
                    indexingService.deleteDocument(document.getId(), document.getTenantId());
                }
                default -> log.warn("Unknown document status in event: id={}, status={}",
                        document.getId(), document.getStatus());
            }
        } catch (Exception e) {
            log.error("Failed to process document event: key={}, value={}",
                    record.key(), record.value(), e);
            // In production, send to dead letter topic
        }
    }

    @KafkaListener(
            topics = "${searchflow.kafka.topics.document-ingestion:document-ingestion}",
            groupId = "${searchflow.kafka.consumer.group-id:search-service-consumer}",
            concurrency = "${searchflow.kafka.consumer.concurrency:3}"
    )
    public void handleIngestionEvent(ConsumerRecord<String, String> record) {
        log.debug("Received ingestion event: partition={}, offset={}, key={}",
                record.partition(), record.offset(), record.key());

        try {
            Document document = objectMapper.readValue(record.value(), Document.class);
            log.info("Processing ingestion event: id={}, status={}", document.getId(), document.getStatus());

            // Mark as indexed and index in Elasticsearch
            document.markIndexed();
            indexingService.indexDocument(document);
        } catch (Exception e) {
            log.error("Failed to process ingestion event: key={}", record.key(), e);
        }
    }
}
