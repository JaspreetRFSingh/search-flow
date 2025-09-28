package com.searchflow.ingestion.producer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.Document;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Slf4j
@Component
@RequiredArgsConstructor
public class DocumentEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public void sendDocumentEvent(Document document, String topic) {
        log.debug("Sending document event to Kafka: topic={}, documentId={}", topic, document.getId());

        String key = document.getId();
        String value;
        try {
            value = objectMapper.writeValueAsString(document);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize document for Kafka: id={}", document.getId(), e);
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.KAFKA_PRODUCER_ERROR,
                    "Failed to serialize document", e);
        }

        CompletableFuture<SendResult<String, String>> future = kafkaTemplate.send(topic, key, value);

        future.whenComplete((result, ex) -> {
            if (ex == null) {
                log.info("Document event sent successfully: topic={}, partition={}, offset={}, documentId={}",
                        topic,
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset(),
                        document.getId());
            } else {
                log.error("Failed to send document event: topic={}, documentId={}",
                        topic, document.getId(), ex);
            }
        });

        future.exceptionally(ex -> {
            log.error("Document event send failed: topic={}, documentId={}",
                    topic, document.getId(), ex);
            return null;
        });
    }

    public void sendDocumentEventAsync(Document document, String topic,
                                       Runnable onSuccess, java.util.function.Consumer<Throwable> onFailure) {
        log.debug("Sending document event async to Kafka: topic={}, documentId={}", topic, document.getId());

        String key = document.getId();
        String value;
        try {
            value = objectMapper.writeValueAsString(document);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize document for Kafka: id={}", document.getId(), e);
            onFailure.accept(e);
            return;
        }

        CompletableFuture<SendResult<String, String>> future = kafkaTemplate.send(topic, key, value);

        future.thenAccept(result -> {
            log.debug("Document event sent: topic={}, partition={}, offset={}",
                    topic,
                    result.getRecordMetadata().partition(),
                    result.getRecordMetadata().offset());
            if (onSuccess != null) {
                onSuccess.run();
            }
        });

        future.exceptionally(ex -> {
            log.error("Document event send failed: topic={}, documentId={}",
                    topic, document.getId(), ex);
            if (onFailure != null) {
                onFailure.accept(ex);
            }
            return null;
        });
    }

    public void sendBatchEvents(java.util.List<Document> documents, String topic) {
        log.info("Sending batch of {} document events to Kafka: topic={}", documents.size(), topic);

        for (Document document : documents) {
            sendDocumentEvent(document, topic);
        }

        kafkaTemplate.flush();
        log.info("Batch of {} document events sent to Kafka: topic={}", documents.size(), topic);
    }
}
