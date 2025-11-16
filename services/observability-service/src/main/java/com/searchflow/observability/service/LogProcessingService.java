package com.searchflow.observability.service;

import com.searchflow.common.telemetry.model.TelemetryEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
public class LogProcessingService {

    private final List<TelemetryEvent> logStore = new ArrayList<>();
    private static final int MAX_LOG_STORE_SIZE = 100000;

    // Common log patterns for parsing
    private static final Pattern TIMESTAMP_PATTERN = Pattern.compile(
            "(\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}:\\d{2})");
    private static final Pattern LEVEL_PATTERN = Pattern.compile(
            "\\b(DEBUG|INFO|WARN|ERROR|FATAL|TRACE)\\b");
    private static final Pattern TRACE_ID_PATTERN = Pattern.compile(
            "\\[traceId=([a-f0-9-]+)\\]");
    private static final Pattern SPAN_ID_PATTERN = Pattern.compile(
            "\\[spanId=([a-f0-9-]+)\\]");

    public void processLog(TelemetryEvent event) {
        log.debug("Processing log event: service={}, type={}",
                event.getServiceName(), event.getType());

        // Enrich the log event
        TelemetryEvent enriched = enrichLogEvent(event);

        synchronized (logStore) {
            logStore.add(enriched);
            if (logStore.size() > MAX_LOG_STORE_SIZE) {
                logStore.subList(0, logStore.size() - MAX_LOG_STORE_SIZE).clear();
            }
        }
    }

    public Map<String, Object> queryLogs(String service, Long from, Long to, int limit) {
        List<Map<String, Object>> results = new ArrayList<>();

        synchronized (logStore) {
            for (TelemetryEvent event : logStore) {
                if (service != null && !service.equals(event.getServiceName())) {
                    continue;
                }

                if (from != null && event.getTimestamp() != null
                        && event.getTimestamp().toEpochMilli() < from) {
                    continue;
                }

                if (to != null && event.getTimestamp() != null
                        && event.getTimestamp().toEpochMilli() > to) {
                    continue;
                }

                Map<String, Object> result = new HashMap<>();
                result.put("id", event.getId());
                result.put("service", event.getServiceName());
                result.put("host", event.getHost());
                result.put("timestamp", event.getTimestamp());
                result.put("labels", event.getLabels());
                result.put("payload", event.getPayload());

                results.add(result);

                if (results.size() >= limit) break;
            }
        }

        return Map.of(
                "logs", results,
                "count", results.size()
        );
    }

    public Map<String, Long> getLogLevelsCount(String service) {
        Map<String, Long> counts = new HashMap<>();
        counts.put("DEBUG", 0L);
        counts.put("INFO", 0L);
        counts.put("WARN", 0L);
        counts.put("ERROR", 0L);
        counts.put("FATAL", 0L);

        synchronized (logStore) {
            for (TelemetryEvent event : logStore) {
                if (service != null && !service.equals(event.getServiceName())) {
                    continue;
                }

                String level = extractLogLevel(event);
                if (level != null && counts.containsKey(level)) {
                    counts.put(level, counts.get(level) + 1);
                }
            }
        }

        return counts;
    }

    public List<String> searchLogs(String keyword, String service, int limit) {
        List<String> results = new ArrayList<>();

        synchronized (logStore) {
            for (TelemetryEvent event : logStore) {
                if (service != null && !service.equals(event.getServiceName())) {
                    continue;
                }

                String message = String.valueOf(event.getPayload().getOrDefault("message", ""));
                if (message.toLowerCase().contains(keyword.toLowerCase())) {
                    results.add(message);
                }

                if (results.size() >= limit) break;
            }
        }

        return results;
    }

    private TelemetryEvent enrichLogEvent(TelemetryEvent event) {
        Map<String, Object> payload = new HashMap<>(event.getPayload());

        // Extract structured data from message
        String message = String.valueOf(payload.getOrDefault("message", ""));

        // Extract trace ID
        Matcher traceMatcher = TRACE_ID_PATTERN.matcher(message);
        if (traceMatcher.find()) {
            payload.put("traceId", traceMatcher.group(1));
        }

        // Extract span ID
        Matcher spanMatcher = SPAN_ID_PATTERN.matcher(message);
        if (spanMatcher.find()) {
            payload.put("spanId", spanMatcher.group(1));
        }

        // Extract log level
        String level = extractLogLevel(event);
        if (level != null) {
            payload.put("level", level);
        }

        // Add environment label if missing
        if (event.getLabels() != null && event.getLabels().get("environment") == null) {
            payload.put("environment", "development");
        }

        return TelemetryEvent.builder()
                .id(event.getId())
                .type(event.getType())
                .serviceName(event.getServiceName())
                .host(event.getHost())
                .environment(event.getEnvironment())
                .timestamp(event.getTimestamp())
                .labels(event.getLabels())
                .payload(payload)
                .build();
    }

    private String extractLogLevel(TelemetryEvent event) {
        // Check payload first
        Object level = event.getPayload().get("level");
        if (level != null) {
            return level.toString().toUpperCase();
        }

        // Try to extract from message
        String message = String.valueOf(event.getPayload().getOrDefault("message", ""));
        Matcher matcher = LEVEL_PATTERN.matcher(message);
        if (matcher.find()) {
            return matcher.group(1);
        }

        return "INFO";
    }
}
