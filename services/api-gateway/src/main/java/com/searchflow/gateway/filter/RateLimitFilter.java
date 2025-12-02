package com.searchflow.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Slf4j
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    private final ReactiveStringRedisTemplate redisTemplate;

    private static final String RATE_LIMIT_PREFIX = "ratelimit:";
    private static final int DEFAULT_REQUESTS_PER_MINUTE = 60;
    private static final Duration WINDOW_DURATION = Duration.ofMinutes(1);

    public RateLimitFilter(ReactiveStringRedisTemplate redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String clientId = getClientId(exchange);
        String path = exchange.getRequest().getPath().value();
        String key = RATE_LIMIT_PREFIX + clientId + ":" + normalizePath(path);

        return redisTemplate.opsForValue().increment(key)
                .flatMap(count -> {
                    if (count == 1) {
                        // Set expiry on first request in window
                        return redisTemplate.expire(key, WINDOW_DURATION)
                                .then(Mono.just(count));
                    }
                    return Mono.just(count);
                })
                .flatMap(count -> {
                    if (count > DEFAULT_REQUESTS_PER_MINUTE) {
                        log.warn("Rate limit exceeded for client: {}, path={}, count={}",
                                clientId, path, count);

                        exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                        exchange.getResponse().getHeaders().add("X-RateLimit-Limit",
                                String.valueOf(DEFAULT_REQUESTS_PER_MINUTE));
                        exchange.getResponse().getHeaders().add("X-RateLimit-Remaining", "0");
                        exchange.getResponse().getHeaders().add("X-RateLimit-Retry-After",
                                String.valueOf(WINDOW_DURATION.getSeconds()));

                        return exchange.getResponse().setComplete();
                    }

                    // Add rate limit headers
                    long remaining = DEFAULT_REQUESTS_PER_MINUTE - count;
                    exchange.getResponse().getHeaders().add("X-RateLimit-Limit",
                            String.valueOf(DEFAULT_REQUESTS_PER_MINUTE));
                    exchange.getResponse().getHeaders().add("X-RateLimit-Remaining",
                            String.valueOf(remaining));

                    return chain.filter(exchange);
                })
                .onErrorResume(e -> {
                    // If Redis is unavailable, allow the request
                    log.error("Rate limiting failed, allowing request: {}", e.getMessage());
                    return chain.filter(exchange);
                });
    }

    @Override
    public int getOrder() {
        return -100; // Run early in the filter chain
    }

    private String getClientId(ServerWebExchange exchange) {
        // Try X-Client-ID header first
        String clientId = exchange.getRequest().getHeaders().getFirst("X-Client-ID");
        if (clientId != null && !clientId.isBlank()) {
            return clientId;
        }

        // Fall back to IP address
        String remoteAddress = exchange.getRequest().getRemoteAddress() != null
                ? exchange.getRequest().getRemoteAddress().getAddress().getHostAddress()
                : "unknown";

        return "ip:" + remoteAddress;
    }

    private String normalizePath(String path) {
        // Normalize path for rate limiting (remove IDs, etc.)
        return path.replaceAll("/[a-f0-9-]{8,}", "/:id")
                .replaceAll("/\\d+", "/:id");
    }
}
