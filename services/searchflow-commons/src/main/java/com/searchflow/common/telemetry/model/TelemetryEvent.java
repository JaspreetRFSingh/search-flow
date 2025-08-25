package com.searchflow.common.telemetry.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TelemetryEvent {

    private String id;
    private TelemetryType type;
    private String serviceName;
    private String host;
    private String environment;
    private Instant timestamp;
    private Map<String, String> labels;
    private Map<String, Object> payload;

    public static TelemetryEvent metric(String serviceName, String host,
                                        Map<String, String> labels, Map<String, Object> payload) {
        return TelemetryEvent.builder()
                .id(UUID.randomUUID().toString())
                .type(TelemetryType.METRIC)
                .serviceName(serviceName)
                .host(host)
                .timestamp(Instant.now())
                .labels(labels)
                .payload(payload)
                .build();
    }

    public static TelemetryEvent trace(String serviceName, String host,
                                       Map<String, String> labels, Map<String, Object> payload) {
        return TelemetryEvent.builder()
                .id(UUID.randomUUID().toString())
                .type(TelemetryType.TRACE)
                .serviceName(serviceName)
                .host(host)
                .timestamp(Instant.now())
                .labels(labels)
                .payload(payload)
                .build();
    }

    public static TelemetryEvent log(String serviceName, String host,
                                     Map<String, String> labels, Map<String, Object> payload) {
        return TelemetryEvent.builder()
                .id(UUID.randomUUID().toString())
                .type(TelemetryType.LOG)
                .serviceName(serviceName)
                .host(host)
                .timestamp(Instant.now())
                .labels(labels)
                .payload(payload)
                .build();
    }

    @Getter
    @AllArgsConstructor
    public enum TelemetryType {
        METRIC("metric"),
        TRACE("trace"),
        LOG("log");

        private final String value;

        @JsonValue
        public String getValue() {
            return value;
        }

        @JsonCreator
        public static TelemetryType fromValue(String value) {
            for (TelemetryType type : values()) {
                if (type.value.equalsIgnoreCase(value)) {
                    return type;
                }
            }
            throw new IllegalArgumentException("Unknown TelemetryType: " + value);
        }
    }
}
