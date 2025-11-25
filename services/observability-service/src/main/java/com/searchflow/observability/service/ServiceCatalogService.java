package com.searchflow.observability.service;

import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
public class ServiceCatalogService {

    private final Map<String, ServiceInfo> serviceRegistry = new ConcurrentHashMap<>();
    private final Map<String, List<String>> dependencyGraph = new ConcurrentHashMap<>();
    private final Map<String, ServiceHealth> healthStatus = new ConcurrentHashMap<>();

    public ServiceCatalogService() {
        // Register known services
        registerService(ServiceInfo.builder()
                .name("storage-service")
                .version("1.0.0")
                .port(8081)
                .description("Unified storage abstraction layer")
                .team("platform")
                .build());

        registerService(ServiceInfo.builder()
                .name("ingestion-service")
                .version("1.0.0")
                .port(8082)
                .description("Document ingestion with Kafka")
                .team("platform")
                .build());

        registerService(ServiceInfo.builder()
                .name("search-service")
                .version("1.0.0")
                .port(8083)
                .description("Elasticsearch query engine")
                .team("search")
                .build());

        registerService(ServiceInfo.builder()
                .name("observability-service")
                .version("1.0.0")
                .port(8084)
                .description("Telemetry pipeline")
                .team("platform")
                .build());

        registerService(ServiceInfo.builder()
                .name("api-gateway")
                .version("1.0.0")
                .port(8080)
                .description("Spring Cloud Gateway")
                .team("platform")
                .build());

        // Define dependencies
        addDependency("api-gateway", "storage-service");
        addDependency("api-gateway", "ingestion-service");
        addDependency("api-gateway", "search-service");
        addDependency("api-gateway", "observability-service");
        addDependency("ingestion-service", "storage-service");
        addDependency("search-service", "storage-service");
        addDependency("observability-service", "storage-service");
    }

    public void registerService(ServiceInfo service) {
        log.info("Registering service: name={}, version={}", service.getName(), service.getVersion());
        serviceRegistry.put(service.getName(), service);
        healthStatus.put(service.getName(), ServiceHealth.builder()
                .serviceName(service.getName())
                .status("UNKNOWN")
                .lastCheck(Instant.now())
                .build());
    }

    public void addDependency(String fromService, String toService) {
        dependencyGraph.computeIfAbsent(fromService, k -> new ArrayList<>())
                .add(toService);
    }

    public void updateHealth(String serviceName, String status, String details) {
        healthStatus.put(serviceName, ServiceHealth.builder()
                .serviceName(serviceName)
                .status(status)
                .details(details)
                .lastCheck(Instant.now())
                .build());
    }

    public ServiceInfo getService(String name) {
        return serviceRegistry.get(name);
    }

    public List<ServiceInfo> getAllServices() {
        return new ArrayList<>(serviceRegistry.values());
    }

    public List<String> getDependencies(String serviceName) {
        return dependencyGraph.getOrDefault(serviceName, List.of());
    }

    public Map<String, Object> getDependencyGraph() {
        Map<String, Object> graph = new HashMap<>();

        List<Map<String, Object>> nodes = new ArrayList<>();
        for (ServiceInfo service : serviceRegistry.values()) {
            ServiceHealth health = healthStatus.get(service.getName());
            nodes.add(Map.of(
                    "id", service.getName(),
                    "name", service.getName(),
                    "version", service.getVersion(),
                    "port", service.getPort(),
                    "team", service.getTeam(),
                    "health", health != null ? health.getStatus() : "UNKNOWN"
            ));
        }

        List<Map<String, String>> edges = new ArrayList<>();
        for (Map.Entry<String, List<String>> entry : dependencyGraph.entrySet()) {
            for (String dep : entry.getValue()) {
                edges.add(Map.of(
                        "from", entry.getKey(),
                        "to", dep
                ));
            }
        }

        graph.put("nodes", nodes);
        graph.put("edges", edges);

        return graph;
    }

    public Map<String, Object> getHealthOverview() {
        Map<String, Object> overview = new HashMap<>();
        Map<String, Integer> statusCounts = new HashMap<>();

        for (ServiceHealth health : healthStatus.values()) {
            statusCounts.merge(health.getStatus(), 1, Integer::sum);
        }

        overview.put("totalServices", serviceRegistry.size());
        overview.put("statusCounts", statusCounts);
        overview.put("services", healthStatus);

        return overview;
    }

    public List<String> getDownstreamServices(String serviceName) {
        List<String> downstream = new ArrayList<>();
        collectDownstream(serviceName, downstream, new java.util.HashSet<>());
        return downstream;
    }

    private void collectDownstream(String serviceName, List<String> result, java.util.Set<String> visited) {
        if (visited.contains(serviceName)) return;
        visited.add(serviceName);

        List<String> deps = dependencyGraph.get(serviceName);
        if (deps != null) {
            for (String dep : deps) {
                if (!result.contains(dep)) {
                    result.add(dep);
                }
                collectDownstream(dep, result, visited);
            }
        }
    }

    @Data
    @Builder
    public static class ServiceInfo {
        private String name;
        private String version;
        private int port;
        private String description;
        private String team;
        private Map<String, String> endpoints;
        private Map<String, String> metadata;
    }

    @Data
    @Builder
    public static class ServiceHealth {
        private String serviceName;
        private String status;
        private String details;
        private Instant lastCheck;
    }
}
