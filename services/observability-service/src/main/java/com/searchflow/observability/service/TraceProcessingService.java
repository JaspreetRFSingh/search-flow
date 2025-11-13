package com.searchflow.observability.service;

import com.searchflow.common.telemetry.model.TraceSpan;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class TraceProcessingService {

    private final Map<String, List<TraceSpan>> traceStore = new ConcurrentHashMap<>();
    private static final int MAX_TRACES_PER_TRACE = 10000;

    public void processSpan(TraceSpan span) {
        log.debug("Processing trace span: traceId={}, spanId={}, operation={}",
                span.getTraceId(), span.getSpanId(), span.getOperationName());

        traceStore.computeIfAbsent(span.getTraceId(), k -> new ArrayList<>())
                .add(span);

        // Trim if needed
        List<TraceSpan> spans = traceStore.get(span.getTraceId());
        if (spans.size() > MAX_TRACES_PER_TRACE) {
            traceStore.put(span.getTraceId(), new ArrayList<>(spans.subList(
                    spans.size() - MAX_TRACES_PER_TRACE, spans.size())));
        }

        // Write to Cassandra
        writeToCassandra(span);
    }

    public Map<String, Object> queryTraces(String service, Long from, Long to, int limit) {
        List<Map<String, Object>> results = new ArrayList<>();
        int count = 0;

        for (Map.Entry<String, List<TraceSpan>> entry : traceStore.entrySet()) {
            String traceId = entry.getKey();
            List<TraceSpan> spans = entry.getValue();

            if (service != null) {
                boolean matchesService = spans.stream()
                        .anyMatch(s -> service.equals(s.getServiceName()));
                if (!matchesService) continue;
            }

            if (from != null) {
                boolean inRange = spans.stream()
                        .anyMatch(s -> s.getStartTime() >= from);
                if (!inRange) continue;
            }

            if (to != null) {
                boolean inRange = spans.stream()
                        .anyMatch(s -> s.getStartTime() <= to);
                if (!inRange) continue;
            }

            // Find root span
            TraceSpan rootSpan = spans.stream()
                    .filter(TraceSpan::isRootSpan)
                    .findFirst()
                    .orElse(spans.getFirst());

            Map<String, Object> traceInfo = new HashMap<>();
            traceInfo.put("traceId", traceId);
            traceInfo.put("rootOperation", rootSpan.getOperationName());
            traceInfo.put("rootService", rootSpan.getServiceName());
            traceInfo.put("spanCount", spans.size());
            traceInfo.put("startTime", rootSpan.getStartTime());
            traceInfo.put("duration", calculateTraceDuration(spans));
            traceInfo.put("hasErrors", spans.stream().anyMatch(s ->
                    s.getStatus() == TraceSpan.SpanStatus.ERROR));

            results.add(traceInfo);
            count++;

            if (count >= limit) break;
        }

        return Map.of(
                "traces", results,
                "count", results.size()
        );
    }

    public Map<String, Object> getTraceDetail(String traceId) {
        List<TraceSpan> spans = traceStore.get(traceId);
        if (spans == null) {
            return Map.of("error", "Trace not found: " + traceId);
        }

        List<Map<String, Object>> spanDetails = new ArrayList<>();
        for (TraceSpan span : spans) {
            Map<String, Object> detail = new HashMap<>();
            detail.put("spanId", span.getSpanId());
            detail.put("parentSpanId", span.getParentSpanId());
            detail.put("operation", span.getOperationName());
            detail.put("service", span.getServiceName());
            detail.put("startTime", span.getStartTime());
            detail.put("duration", span.getDurationMs());
            detail.put("status", span.getStatus().getValue());
            detail.put("tags", span.getTags());
            detail.put("logs", span.getLogs());
            spanDetails.add(detail);
        }

        return Map.of(
                "traceId", traceId,
                "spans", spanDetails,
                "spanCount", spans.size()
        );
    }

    private long calculateTraceDuration(List<TraceSpan> spans) {
        if (spans.isEmpty()) return 0;

        long minStart = spans.stream()
                .mapToLong(TraceSpan::getStartTime)
                .min()
                .orElse(0);

        long maxEnd = spans.stream()
                .mapToLong(s -> s.getStartTime() + (s.getDurationMs() != null ? s.getDurationMs() : 0))
                .max()
                .orElse(0);

        return maxEnd - minStart;
    }

    private void writeToCassandra(TraceSpan span) {
        // In production, use DataStax Java driver to write to Cassandra
        // Example:
        // session.execute(
        //     SimpleStatement.newInstance(
        //         "INSERT INTO traces (trace_id, span_id, parent_span_id, service, operation, start_time, duration, status) " +
        //         "VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        //         span.getTraceId(), span.getSpanId(), span.getParentSpanId(),
        //         span.getServiceName(), span.getOperationName(), span.getStartTime(),
        //         span.getDurationMs(), span.getStatus().getValue()
        //     )
        // );
        log.debug("Writing span to Cassandra: traceId={}, spanId={}", span.getTraceId(), span.getSpanId());
    }
}
