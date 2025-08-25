package com.searchflow.common.telemetry.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceSpan {

    private String traceId;
    private String spanId;
    private String parentSpanId;
    private String serviceName;
    private String operationName;
    private Long startTime;
    private Long durationMs;
    private SpanStatus status;
    private Map<String, String> tags;
    private List<LogEntry> logs;
    private String host;

    public boolean isRootSpan() {
        return parentSpanId == null || parentSpanId.isEmpty();
    }

    public static TraceSpan rootSpan(String traceId, String spanId, String serviceName,
                                     String operationName, String host) {
        return TraceSpan.builder()
                .traceId(traceId)
                .spanId(spanId)
                .serviceName(serviceName)
                .operationName(operationName)
                .startTime(System.currentTimeMillis())
                .status(SpanStatus.OK)
                .host(host)
                .build();
    }

    public static TraceSpan childSpan(String traceId, String spanId, String parentSpanId,
                                      String serviceName, String operationName, String host) {
        return TraceSpan.builder()
                .traceId(traceId)
                .spanId(spanId)
                .parentSpanId(parentSpanId)
                .serviceName(serviceName)
                .operationName(operationName)
                .startTime(System.currentTimeMillis())
                .status(SpanStatus.OK)
                .host(host)
                .build();
    }

    public TraceSpan withDuration(Long durationMs) {
        this.durationMs = durationMs;
        return this;
    }

    public TraceSpan withStatus(SpanStatus status) {
        this.status = status;
        return this;
    }

    public TraceSpan withTag(String key, String value) {
        if (this.tags == null) {
            this.tags = new java.util.HashMap<>();
        }
        this.tags.put(key, value);
        return this;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LogEntry {
        private Long timestamp;
        private String level;
        private String message;
        private Map<String, String> fields;

        public static LogEntry info(String message) {
            return LogEntry.builder()
                    .timestamp(System.currentTimeMillis())
                    .level("INFO")
                    .message(message)
                    .build();
        }

        public static LogEntry error(String message) {
            return LogEntry.builder()
                    .timestamp(System.currentTimeMillis())
                    .level("ERROR")
                    .message(message)
                    .build();
        }

        public static LogEntry warn(String message) {
            return LogEntry.builder()
                    .timestamp(System.currentTimeMillis())
                    .level("WARN")
                    .message(message)
                    .build();
        }
    }

    @Getter
    @AllArgsConstructor
    public enum SpanStatus {
        OK(0, "ok"),
        ERROR(1, "error"),
        CANCELLED(2, "cancelled"),
        UNKNOWN(3, "unknown");

        private final int code;
        private final String value;

        @JsonValue
        public String getValue() {
            return value;
        }

        @JsonCreator
        public static SpanStatus fromValue(String value) {
            for (SpanStatus status : values()) {
                if (status.value.equalsIgnoreCase(value)) {
                    return status;
                }
            }
            return UNKNOWN;
        }

        public static SpanStatus fromCode(int code) {
            for (SpanStatus status : values()) {
                if (status.code == code) {
                    return status;
                }
            }
            return UNKNOWN;
        }
    }
}
