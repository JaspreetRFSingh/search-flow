package com.searchflow.observability.service;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class AlertingService {

    private final List<AlertRule> alertRules = new ArrayList<>();
    private final List<Alert> alertHistory = new ArrayList<>();
    private final Map<String, AlertRouting> routingConfig = new ConcurrentHashMap<>();
    private final AtomicLong alertCounter = new AtomicLong(0);

    private static final int MAX_ALERT_HISTORY = 10000;

    public AlertingService() {
        // Default routing configurations
        routingConfig.put("CRITICAL", new AlertRouting("pagerduty", "critical-alerts"));
        routingConfig.put("WARNING", new AlertRouting("slack", "warnings"));
        routingConfig.put("INFO", new AlertRouting("email", "info-alerts"));

        // Default alert rules
        alertRules.add(AlertRule.builder()
                .name("high_error_rate")
                .metricName("error_rate")
                .operator(">")
                .threshold(5.0)
                .severity("CRITICAL")
                .description("Error rate exceeds 5%")
                .enabled(true)
                .build());

        alertRules.add(AlertRule.builder()
                .name("high_latency")
                .metricName("latency_p99")
                .operator(">")
                .threshold(1000.0)
                .severity("WARNING")
                .description("P99 latency exceeds 1000ms")
                .enabled(true)
                .build());

        alertRules.add(AlertRule.builder()
                .name("high_cpu")
                .metricName("cpu_usage")
                .operator(">")
                .threshold(90.0)
                .severity("WARNING")
                .description("CPU usage exceeds 90%")
                .enabled(true)
                .build());
    }

    public void triggerAlert(Alert alert) {
        log.warn("Alert triggered: type={}, severity={}, metric={}",
                alert.getAlertType(), alert.getSeverity(), alert.getMetricName());

        alert.setId(alertCounter.incrementAndGet());
        alert.setTimestamp(Instant.now());

        synchronized (alertHistory) {
            alertHistory.add(alert);
            if (alertHistory.size() > MAX_ALERT_HISTORY) {
                alertHistory.subList(0, alertHistory.size() - MAX_ALERT_HISTORY).clear();
            }
        }

        // Route the alert
        routeAlert(alert);
    }

    public void evaluateRules(Map<String, Double> metrics) {
        for (AlertRule rule : alertRules) {
            if (!rule.isEnabled()) continue;

            Double metricValue = metrics.get(rule.getMetricName());
            if (metricValue == null) continue;

            boolean triggered = switch (rule.getOperator()) {
                case ">" -> metricValue > rule.getThreshold();
                case ">=" -> metricValue >= rule.getThreshold();
                case "<" -> metricValue < rule.getThreshold();
                case "<=" -> metricValue <= rule.getThreshold();
                case "==" -> Math.abs(metricValue - rule.getThreshold()) < 0.001;
                default -> false;
            };

            if (triggered) {
                triggerAlert(Alert.builder()
                        .alertType("RULE_TRIGGERED")
                        .metricName(rule.getMetricName())
                        .severity(rule.getSeverity())
                        .message("Rule '%s' triggered: %s %s %.2f (current: %.2f)"
                                .formatted(rule.getName(), rule.getMetricName(),
                                        rule.getOperator(), rule.getThreshold(), metricValue))
                        .currentValue(metricValue)
                        .threshold(rule.getThreshold())
                        .build());
            }
        }
    }

    public List<Alert> getRecentAlerts(int limit, String severity) {
        synchronized (alertHistory) {
            List<Alert> filtered = new ArrayList<>();

            for (int i = alertHistory.size() - 1; i >= 0 && filtered.size() < limit; i--) {
                Alert alert = alertHistory.get(i);
                if (severity == null || severity.equals(alert.getSeverity())) {
                    filtered.add(alert);
                }
            }

            return filtered;
        }
    }

    public Map<String, Object> getAlertStats() {
        synchronized (alertHistory) {
            long critical = alertHistory.stream().filter(a -> "CRITICAL".equals(a.getSeverity())).count();
            long warning = alertHistory.stream().filter(a -> "WARNING".equals(a.getSeverity())).count();
            long info = alertHistory.stream().filter(a -> "INFO".equals(a.getSeverity())).count();

            return Map.of(
                    "total", alertHistory.size(),
                    "critical", critical,
                    "warning", warning,
                    "info", info,
                    "rules", alertRules.size(),
                    "enabledRules", alertRules.stream().filter(AlertRule::isEnabled).count()
            );
        }
    }

    public void addAlertRule(AlertRule rule) {
        alertRules.add(rule);
        log.info("Added alert rule: name={}, metric={}", rule.getName(), rule.getMetricName());
    }

    private void routeAlert(Alert alert) {
        AlertRouting routing = routingConfig.get(alert.getSeverity());
        if (routing != null) {
            log.info("Routing alert to {}: channel={}, severity={}",
                    routing.getChannel(), routing.getChannelTarget(), alert.getSeverity());
            // In production, send to actual notification service
        } else {
            log.warn("No routing configured for severity: {}", alert.getSeverity());
        }
    }

    @Data
    @Builder
    public static class Alert {
        private long id;
        private String alertType;
        private String metricName;
        private String severity;
        private String message;
        private Double currentValue;
        private Double threshold;
        private Instant timestamp;
    }

    @Data
    @Builder
    public static class AlertRule {
        private String name;
        private String metricName;
        private String operator;
        private double threshold;
        private String severity;
        private String description;
        @Builder.Default
        private boolean enabled = true;
    }

    public record AlertRouting(String channel, String channelTarget) {}
}
