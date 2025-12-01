package com.searchflow.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                // Storage Service routes
                .route("storage-service", r -> r
                        .path("/api/v1/documents/**")
                        .filters(f -> f
                                .stripPrefix(0)
                                .addRequestHeader("X-Gateway-Service", "storage-service")
                                .circuitBreaker(config -> config
                                        .setName("storageCircuitBreaker")
                                        .setFallbackUri("forward:/fallback/storage"))
                                .retry(config -> config
                                        .setRetries(3)
                                        .setStatuses(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE))
                        )
                        .uri("lb://storage-service"))

                // Ingestion Service routes
                .route("ingestion-service", r -> r
                        .path("/api/v1/ingest/**")
                        .filters(f -> f
                                .stripPrefix(0)
                                .addRequestHeader("X-Gateway-Service", "ingestion-service")
                                .circuitBreaker(config -> config
                                        .setName("ingestionCircuitBreaker")
                                        .setFallbackUri("forward:/fallback/ingestion"))
                                .retry(config -> config
                                        .setRetries(2)
                                        .setStatuses(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE))
                        )
                        .uri("lb://ingestion-service"))

                // Search Service routes
                .route("search-service", r -> r
                        .path("/api/v1/search/**")
                        .filters(f -> f
                                .stripPrefix(0)
                                .addRequestHeader("X-Gateway-Service", "search-service")
                                .circuitBreaker(config -> config
                                        .setName("searchCircuitBreaker")
                                        .setFallbackUri("forward:/fallback/search"))
                                .retry(config -> config
                                        .setRetries(3)
                                        .setStatuses(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE))
                        )
                        .uri("lb://search-service"))

                // Observability Service routes
                .route("observability-service", r -> r
                        .path("/api/v1/telemetry/**")
                        .filters(f -> f
                                .stripPrefix(0)
                                .addRequestHeader("X-Gateway-Service", "observability-service")
                                .circuitBreaker(config -> config
                                        .setName("observabilityCircuitBreaker")
                                        .setFallbackUri("forward:/fallback/observability"))
                        )
                        .uri("lb://observability-service"))

                // Health check route
                .route("health", r -> r
                        .path("/health")
                        .filters(f -> f
                                .addResponseHeader("X-Gateway-Health", "true"))
                        .uri("no://op"))

                .build();
    }
}
