package com.searchflow.observability.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class AnomalyDetectionService {

    private final Map<String, List<Double>> metricHistory = new ConcurrentHashMap<>();
    private final Map<String, AnomalyConfig> anomalyConfigs = new ConcurrentHashMap<>();
    private final AlertingService alertingService;

    private static final int DEFAULT_WINDOW_SIZE = 100;
    private static final double DEFAULT_ZSCORE_THRESHOLD = 3.0;

    public AnomalyDetectionService(AlertingService alertingService) {
        this.alertingService = alertingService;

        // Default configs
        anomalyConfigs.put("request_rate", new AnomalyConfig(50, 3.0));
        anomalyConfigs.put("error_rate", new AnomalyConfig(30, 2.5));
        anomalyConfigs.put("latency_p99", new AnomalyConfig(100, 3.0));
        anomalyConfigs.put("cpu_usage", new AnomalyConfig(60, 2.5));
        anomalyConfigs.put("memory_usage", new AnomalyConfig(60, 2.5));
    }

    public void analyzeMetric(String metricName, double value) {
        List<Double> history = metricHistory.computeIfAbsent(metricName,
                k -> new ArrayList<>());

        history.add(value);

        AnomalyConfig config = anomalyConfigs.getOrDefault(metricName,
                new AnomalyConfig(DEFAULT_WINDOW_SIZE, DEFAULT_ZSCORE_THRESHOLD));

        // Keep only the window size
        if (history.size() > config.windowSize()) {
            history.subList(0, history.size() - config.windowSize()).clear();
        }

        // Need at least 10 data points for meaningful analysis
        if (history.size() < 10) {
            return;
        }

        // Z-score analysis
        double zScore = calculateZScore(value, history);
        if (Math.abs(zScore) > config.zscoreThreshold()) {
            log.warn("Anomaly detected for metric {}: value={}, zScore={}, threshold={}",
                    metricName, value, zScore, config.zscoreThreshold());

            // Check moving average deviation
            double movingAvg = calculateMovingAverage(history);
            double deviationPercent = Math.abs((value - movingAvg) / movingAvg * 100);

            if (deviationPercent > 20) {
                log.warn("Significant deviation detected: metric={}, deviation={:.2f}%",
                        metricName, deviationPercent);

                alertingService.triggerAlert(AlertingService.Alert.builder()
                        .metricName(metricName)
                        .alertType("ANOMALY_DETECTED")
                        .severity(deviationPercent > 50 ? "CRITICAL" : "WARNING")
                        .message("Anomaly detected for %s: value=%.2f, zScore=%.2f, deviation=%.2f%%"
                                .formatted(metricName, value, zScore, deviationPercent))
                        .currentValue(value)
                        .threshold(config.zscoreThreshold())
                        .build());
            }
        }
    }

    public Map<String, Object> getAnomalyStatus(String metricName) {
        List<Double> history = metricHistory.get(metricName);
        if (history == null || history.isEmpty()) {
            return Map.of("status", "NO_DATA");
        }

        double current = history.getLast();
        double avg = calculateMovingAverage(history);
        double stdDev = calculateStandardDeviation(history);
        double zScore = stdDev > 0 ? (current - avg) / stdDev : 0;

        return Map.of(
                "metric", metricName,
                "currentValue", current,
                "movingAverage", avg,
                "standardDeviation", stdDev,
                "zScore", zScore,
                "dataPoints", history.size(),
                "isAnomalous", Math.abs(zScore) > 3.0
        );
    }

    public List<String> getAnomalousMetrics() {
        List<String> anomalous = new ArrayList<>();

        for (Map.Entry<String, List<Double>> entry : metricHistory.entrySet()) {
            String metric = entry.getKey();
            List<Double> history = entry.getValue();

            if (history.size() < 10) continue;

            double current = history.getLast();
            double zScore = calculateZScore(current, history);
            AnomalyConfig config = anomalyConfigs.getOrDefault(metric,
                    new AnomalyConfig(DEFAULT_WINDOW_SIZE, DEFAULT_ZSCORE_THRESHOLD));

            if (Math.abs(zScore) > config.zscoreThreshold()) {
                anomalous.add(metric);
            }
        }

        return anomalous;
    }

    private double calculateZScore(double value, List<Double> history) {
        double mean = history.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double stdDev = calculateStandardDeviation(history);

        if (stdDev == 0) return 0;
        return (value - mean) / stdDev;
    }

    private double calculateMovingAverage(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
    }

    private double calculateStandardDeviation(List<Double> values) {
        double mean = values.stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double variance = values.stream()
                .mapToDouble(v -> Math.pow(v - mean, 2))
                .average()
                .orElse(0);
        return Math.sqrt(variance);
    }

    public record AnomalyConfig(int windowSize, double zscoreThreshold) {
        public AnomalyConfig {
            if (windowSize <= 0) windowSize = DEFAULT_WINDOW_SIZE;
            if (zscoreThreshold <= 0) zscoreThreshold = DEFAULT_ZSCORE_THRESHOLD;
        }
    }
}
