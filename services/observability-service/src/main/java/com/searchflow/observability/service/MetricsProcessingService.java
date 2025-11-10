package com.searchflow.observability.service;

import com.searchflow.common.telemetry.model.MetricPoint;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class MetricsProcessingService {

    private final Map<String, MetricPoint> latestMetrics = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> counters = new ConcurrentHashMap<>();
    private final Map<String, List<MetricPoint>> metricHistory = new ConcurrentHashMap<>();

    private static final int MAX_HISTORY_SIZE = 1000;
    private static final String CLICKHOUSE_URL = "jdbc:clickhouse://localhost:8123/searchflow_metrics";
    private static final String CLICKHOUSE_USER = "searchflow";
    private static final String CLICKHOUSE_PASSWORD = "searchflow_secret";

    public void processMetric(MetricPoint metric) {
        String metricKey = buildMetricKey(metric);

        log.debug("Processing metric: key={}, type={}, value={}",
                metricKey, metric.getType(), metric.getValue());

        // Update latest metric
        latestMetrics.put(metricKey, metric);

        // Handle counters
        if (metric.getType() == MetricPoint.MetricType.COUNTER) {
            counters.computeIfAbsent(metricKey, k -> new AtomicLong(0))
                    .addAndGet(metric.getValue().longValue());
        }

        // Store in history for anomaly detection
        metricHistory.computeIfAbsent(metricKey, k -> new ArrayList<>())
                .add(metric);

        // Trim history if needed
        List<MetricPoint> history = metricHistory.get(metricKey);
        if (history.size() > MAX_HISTORY_SIZE) {
            metricHistory.put(metricKey, new ArrayList<>(history.subList(
                    history.size() - MAX_HISTORY_SIZE, history.size())));
        }

        // Write to ClickHouse
        writeToClickHouse(metric);
    }

    public Map<String, Object> queryMetrics(String service, Long from, Long to, int limit) {
        List<Map<String, Object>> results = new ArrayList<>();

        for (Map.Entry<String, MetricPoint> entry : latestMetrics.entrySet()) {
            MetricPoint metric = entry.getValue();

            if (service != null && metric.getLabels() != null
                    && !service.equals(metric.getLabels().getService())) {
                continue;
            }

            Map<String, Object> result = new HashMap<>();
            result.put("name", metric.getName());
            result.put("type", metric.getType().getValue());
            result.put("value", metric.getValue());
            result.put("timestamp", metric.getTimestamp());
            if (metric.getLabels() != null) {
                result.put("service", metric.getLabels().getService());
                result.put("host", metric.getLabels().getHost());
            }

            results.add(result);

            if (results.size() >= limit) break;
        }

        return Map.of(
                "metrics", results,
                "count", results.size()
        );
    }

    public Map<String, Double> getAggregatedMetrics(String service) {
        Map<String, Double> aggregated = new HashMap<>();

        for (Map.Entry<String, MetricPoint> entry : latestMetrics.entrySet()) {
            MetricPoint metric = entry.getValue();

            if (service != null && metric.getLabels() != null
                    && !service.equals(metric.getLabels().getService())) {
                continue;
            }

            String key = metric.getName() + ":" + metric.getType().getValue();
            aggregated.put(key, metric.getValue());
        }

        return aggregated;
    }

    public List<MetricPoint> getMetricHistory(String metricName, int lastN) {
        String key = latestMetrics.keySet().stream()
                .filter(k -> k.contains(metricName))
                .findFirst()
                .orElse(null);

        if (key == null || !metricHistory.containsKey(key)) {
            return List.of();
        }

        List<MetricPoint> history = metricHistory.get(key);
        int start = Math.max(0, history.size() - lastN);
        return history.subList(start, history.size());
    }

    private String buildMetricKey(MetricPoint metric) {
        StringBuilder key = new StringBuilder(metric.getName());
        if (metric.getLabels() != null) {
            if (metric.getLabels().getService() != null) {
                key.append(":service=").append(metric.getLabels().getService());
            }
            if (metric.getLabels().getHost() != null) {
                key.append(":host=").append(metric.getLabels().getHost());
            }
        }
        return key.toString();
    }

    private void writeToClickHouse(MetricPoint metric) {
        try (Connection conn = DriverManager.getConnection(CLICKHOUSE_URL, CLICKHOUSE_USER, CLICKHOUSE_PASSWORD)) {
            String sql = """
                    INSERT INTO metrics (name, type, value, timestamp, service, host, environment, region)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """;

            try (PreparedStatement stmt = conn.prepareStatement(sql)) {
                stmt.setString(1, metric.getName());
                stmt.setString(2, metric.getType().getValue());
                stmt.setDouble(3, metric.getValue());
                stmt.setLong(4, metric.getTimestamp());

                if (metric.getLabels() != null) {
                    stmt.setString(5, metric.getLabels().getService());
                    stmt.setString(6, metric.getLabels().getHost());
                    stmt.setString(7, metric.getLabels().getEnvironment());
                    stmt.setString(8, metric.getLabels().getRegion());
                } else {
                    stmt.setNull(5, java.sql.Types.VARCHAR);
                    stmt.setNull(6, java.sql.Types.VARCHAR);
                    stmt.setNull(7, java.sql.Types.VARCHAR);
                    stmt.setNull(8, java.sql.Types.VARCHAR);
                }

                stmt.executeUpdate();
            }
        } catch (SQLException e) {
            log.error("Failed to write metric to ClickHouse: name={}", metric.getName(), e);
        }
    }
}
