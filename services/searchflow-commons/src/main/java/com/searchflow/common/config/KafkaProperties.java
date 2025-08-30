package com.searchflow.common.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "searchflow.kafka")
public class KafkaProperties {

    private String bootstrapServers = "localhost:9093";
    private String schemaRegistryUrl = "http://localhost:8081";
    private Producer producer = new Producer();
    private Consumer consumer = new Consumer();
    private Map<String, String> topics = Map.of(
            "document-ingestion", "document-ingestion",
            "document-indexing", "document-indexing",
            "telemetry-metrics", "telemetry-metrics",
            "telemetry-traces", "telemetry-traces",
            "telemetry-logs", "telemetry-logs"
    );

    @Getter
    @Setter
    public static class Producer {
        private String keySerializer = "org.apache.kafka.common.serialization.StringSerializer";
        private String valueSerializer = "org.springframework.kafka.support.serializer.JsonSerializer";
        private boolean enableIdempotence = true;
        private int acks = -1; // all
        private int retries = 3;
        private int batchSize = 16384;
        private int lingerMs = 1;
        private int bufferMemory = 33554432;
        private int maxInFlightRequestsPerConnection = 5;
        private String compressionType = "lz4";
    }

    @Getter
    @Setter
    public static class Consumer {
        private String keyDeserializer = "org.apache.kafka.common.serialization.StringDeserializer";
        private String valueDeserializer = "org.springframework.kafka.support.serializer.JsonDeserializer";
        private String groupId = "searchflow-default";
        private String autoOffsetReset = "earliest";
        private boolean enableAutoCommit = false;
        private int maxPollRecords = 500;
        private int maxPollIntervalMs = 300000;
        private int sessionTimeoutMs = 30000;
        private int heartbeatIntervalMs = 10000;
        private int concurrency = 3;
    }
}
