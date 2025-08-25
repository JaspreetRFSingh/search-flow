package com.searchflow.common.telemetry.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricPoint {

    private String name;
    private String description;
    private MetricType type;
    private Double value;
    private Long timestamp;
    private Labels labels;

    public static MetricPoint gauge(String name, Double value, Labels labels) {
        return MetricPoint.builder()
                .name(name)
                .type(MetricType.GAUGE)
                .value(value)
                .timestamp(System.currentTimeMillis())
                .labels(labels)
                .build();
    }

    public static MetricPoint counter(String name, Double value, Labels labels) {
        return MetricPoint.builder()
                .name(name)
                .type(MetricType.COUNTER)
                .value(value)
                .timestamp(System.currentTimeMillis())
                .labels(labels)
                .build();
    }

    public static MetricPoint histogram(String name, Double value, Labels labels) {
        return MetricPoint.builder()
                .name(name)
                .type(MetricType.HISTOGRAM)
                .value(value)
                .timestamp(System.currentTimeMillis())
                .labels(labels)
                .build();
    }

    public static MetricPoint summary(String name, Double value, Labels labels) {
        return MetricPoint.builder()
                .name(name)
                .type(MetricType.SUMMARY)
                .value(value)
                .timestamp(System.currentTimeMillis())
                .labels(labels)
                .build();
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Labels {
        private String service;
        private String host;
        private String environment;
        private String region;
        private Map<String, String> customLabels;

        public static Labels of(String service, String host) {
            return Labels.builder()
                    .service(service)
                    .host(host)
                    .build();
        }

        public static Labels of(String service, String host, String environment) {
            return Labels.builder()
                    .service(service)
                    .host(host)
                    .environment(environment)
                    .build();
        }
    }

    @Getter
    @AllArgsConstructor
    public enum MetricType {
        GAUGE("gauge"),
        COUNTER("counter"),
        HISTOGRAM("histogram"),
        SUMMARY("summary");

        private final String value;

        @JsonValue
        public String getValue() {
            return value;
        }

        @JsonCreator
        public static MetricType fromValue(String value) {
            for (MetricType type : values()) {
                if (type.value.equalsIgnoreCase(value)) {
                    return type;
                }
            }
            throw new IllegalArgumentException("Unknown MetricType: " + value);
        }
    }
}
