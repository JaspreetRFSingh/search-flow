package com.searchflow.observability.controller;

import com.searchflow.common.telemetry.model.MetricPoint;
import com.searchflow.common.telemetry.model.TelemetryEvent;
import com.searchflow.common.telemetry.model.TraceSpan;
import com.searchflow.observability.service.MetricsProcessingService;
import com.searchflow.observability.service.LogProcessingService;
import com.searchflow.observability.service.TraceProcessingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/telemetry")
@RequiredArgsConstructor
public class TelemetryController {

    private final MetricsProcessingService metricsService;
    private final TraceProcessingService traceService;
    private final LogProcessingService logService;

    @PostMapping("/metrics")
    public ResponseEntity<Map<String, Object>> ingestMetrics(@RequestBody List<MetricPoint> metrics) {
        log.debug("Ingesting {} metric points", metrics.size());

        for (MetricPoint metric : metrics) {
            metricsService.processMetric(metric);
        }

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "status", "accepted",
                "count", metrics.size()
        ));
    }

    @PostMapping("/traces")
    public ResponseEntity<Map<String, Object>> ingestTraces(@RequestBody List<TraceSpan> spans) {
        log.debug("Ingesting {} trace spans", spans.size());

        for (TraceSpan span : spans) {
            traceService.processSpan(span);
        }

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "status", "accepted",
                "count", spans.size()
        ));
    }

    @PostMapping("/logs")
    public ResponseEntity<Map<String, Object>> ingestLogs(@RequestBody List<TelemetryEvent> logs) {
        log.debug("Ingesting {} log events", logs.size());

        for (TelemetryEvent event : logs) {
            logService.processLog(event);
        }

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "status", "accepted",
                "count", logs.size()
        ));
    }

    @PostMapping("/events")
    public ResponseEntity<Map<String, Object>> ingestEvents(@RequestBody List<TelemetryEvent> events) {
        log.debug("Ingesting {} telemetry events", events.size());

        for (TelemetryEvent event : events) {
            switch (event.getType()) {
                case METRIC -> metricsService.processMetric(toMetricPoint(event));
                case TRACE -> traceService.processSpan(toTraceSpan(event));
                case LOG -> logService.processLog(event);
            }
        }

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of(
                "status", "accepted",
                "count", events.size()
        ));
    }

    @GetMapping("/query")
    public ResponseEntity<Map<String, Object>> queryTelemetry(
            @RequestParam String type,
            @RequestParam(required = false) String service,
            @RequestParam(required = false) Long from,
            @RequestParam(required = false) Long to,
            @RequestParam(defaultValue = "100") int limit) {

        Map<String, Object> results = switch (type.toLowerCase()) {
            case "metrics" -> metricsService.queryMetrics(service, from, to, limit);
            case "traces" -> traceService.queryTraces(service, from, to, limit);
            case "logs" -> logService.queryLogs(service, from, to, limit);
            default -> Map.of("error", "Unknown telemetry type: " + type);
        };

        return ResponseEntity.ok(results);
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "observability-service"
        ));
    }

    private MetricPoint toMetricPoint(TelemetryEvent event) {
        return MetricPoint.builder()
                .name(String.valueOf(event.getPayload().getOrDefault("name", "unknown")))
                .value(((Number) event.getPayload().getOrDefault("value", 0)).doubleValue())
                .timestamp(event.getTimestamp() != null ? event.getTimestamp().toEpochMilli() : System.currentTimeMillis())
                .labels(MetricPoint.Labels.builder()
                        .service(event.getServiceName())
                        .host(event.getHost())
                        .build())
                .build();
    }

    private TraceSpan toTraceSpan(TelemetryEvent event) {
        return TraceSpan.builder()
                .traceId(String.valueOf(event.getPayload().getOrDefault("traceId", "")))
                .spanId(String.valueOf(event.getPayload().getOrDefault("spanId", "")))
                .serviceName(event.getServiceName())
                .operationName(String.valueOf(event.getPayload().getOrDefault("operation", "")))
                .startTime(event.getTimestamp() != null ? event.getTimestamp().toEpochMilli() : System.currentTimeMillis())
                .host(event.getHost())
                .build();
    }
}
