package com.searchflow.storage.provider.redis;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.Document;
import com.searchflow.common.storage.StorageProvider;
import com.searchflow.common.storage.StorageType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisStorageProvider implements StorageProvider {

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String KEY_PREFIX = "searchflow:doc:";
    private static final String TENANT_INDEX_PREFIX = "searchflow:tenant:";
    private static final String COUNTER_PREFIX = "searchflow:counter:";
    private static final Duration DEFAULT_TTL = Duration.ofHours(24);
    private static final Duration SHORT_TTL = Duration.ofMinutes(30);

    @Override
    public StorageType getType() {
        return StorageType.KEY_VALUE;
    }

    @Override
    public String getProviderName() {
        return "redis";
    }

    @Override
    public Document save(Document document) {
        log.debug("Caching document in Redis: id={}", document.getId());
        try {
            String key = KEY_PREFIX + document.getId();
            String json = objectMapper.writeValueAsString(document);
            redisTemplate.opsForValue().set(key, json, DEFAULT_TTL);

            // Add to tenant index
            String tenantKey = TENANT_INDEX_PREFIX + document.getTenantId();
            redisTemplate.opsForSet().add(tenantKey, document.getId());
            redisTemplate.expire(tenantKey, DEFAULT_TTL);

            return document;
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize document for Redis: id={}", document.getId(), e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.STORAGE_UNAVAILABLE,
                    "Failed to cache document in Redis", e);
        }
    }

    @Override
    public Optional<Document> findById(String id) {
        log.debug("Getting document from Redis cache: id={}", id);
        String key = KEY_PREFIX + id;
        String json = redisTemplate.opsForValue().get(key);
        if (json == null) {
            return Optional.empty();
        }
        try {
            return Optional.of(objectMapper.readValue(json, Document.class));
        } catch (JsonProcessingException e) {
            log.error("Failed to deserialize document from Redis: id={}", id, e);
            return Optional.empty();
        }
    }

    @Override
    public Optional<Document> findByIdAndTenant(String id, String tenantId) {
        return findById(id)
                .filter(doc -> doc.getTenantId().equals(tenantId));
    }

    @Override
    public List<Document> findByTenantId(String tenantId, int page, int size) {
        String tenantKey = TENANT_INDEX_PREFIX + tenantId;
        Set<String> ids = redisTemplate.opsForSet().members(tenantKey);
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyList();
        }

        List<Document> documents = new ArrayList<>();
        int start = page * size;
        int end = Math.min(start + size, ids.size());

        List<String> idList = new ArrayList<>(ids);
        for (int i = start; i < end; i++) {
            findById(idList.get(i)).ifPresent(documents::add);
        }

        return documents;
    }

    @Override
    public boolean exists(String id) {
        String key = KEY_PREFIX + id;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    @Override
    public void delete(String id) {
        log.debug("Deleting document from Redis cache: id={}", id);
        String key = KEY_PREFIX + id;
        redisTemplate.delete(key);
    }

    @Override
    public void deleteByTenantId(String tenantId) {
        log.info("Deleting all cached documents for tenant from Redis: {}", tenantId);
        String tenantKey = TENANT_INDEX_PREFIX + tenantId;
        Set<String> ids = redisTemplate.opsForSet().members(tenantKey);
        if (ids != null) {
            List<String> keys = new ArrayList<>();
            for (String id : ids) {
                keys.add(KEY_PREFIX + id);
            }
            redisTemplate.delete(keys);
        }
        redisTemplate.delete(tenantKey);
    }

    @Override
    public long count() {
        Set<String> keys = redisTemplate.keys(KEY_PREFIX + "*");
        return keys != null ? keys.size() : 0;
    }

    @Override
    public long countByTenantId(String tenantId) {
        String tenantKey = TENANT_INDEX_PREFIX + tenantId;
        return redisTemplate.opsForSet().size(tenantKey);
    }

    @Override
    public boolean healthCheck() {
        try {
            return "PONG".equalsIgnoreCase(redisTemplate.getConnectionFactory()
                    .getConnection().ping());
        } catch (Exception e) {
            log.error("Redis health check failed", e);
            return false;
        }
    }

    // Caching-specific operations

    public void cacheSearchResult(String queryKey, String resultJson, Duration ttl) {
        log.debug("Caching search result: key={}", queryKey);
        redisTemplate.opsForValue().set("searchflow:search:" + queryKey, resultJson, ttl);
    }

    public Optional<String> getCachedSearchResult(String queryKey) {
        String key = "searchflow:search:" + queryKey;
        return Optional.ofNullable(redisTemplate.opsForValue().get(key));
    }

    public long incrementCounter(String counterName) {
        String key = COUNTER_PREFIX + counterName;
        Long value = redisTemplate.opsForValue().increment(key);
        redisTemplate.expire(key, SHORT_TTL);
        return value != null ? value : 0;
    }

    public long getCounter(String counterName) {
        String key = COUNTER_PREFIX + counterName;
        String value = redisTemplate.opsForValue().get(key);
        return value != null ? Long.parseLong(value) : 0;
    }

    public void setWithTTL(String key, String value, Duration ttl) {
        redisTemplate.opsForValue().set("searchflow:custom:" + key, value, ttl);
    }

    public Optional<String> getWithTTL(String key) {
        return Optional.ofNullable(redisTemplate.opsForValue().get("searchflow:custom:" + key));
    }

    public void addToRateLimitWindow(String clientId, Duration window) {
        String key = "searchflow:ratelimit:" + clientId;
        Long count = redisTemplate.opsForValue().increment(key);
        if (count != null && count == 1) {
            redisTemplate.expire(key, window);
        }
    }

    public long getRateLimitCount(String clientId) {
        String key = "searchflow:ratelimit:" + clientId;
        String value = redisTemplate.opsForValue().get(key);
        return value != null ? Long.parseLong(value) : 0;
    }
}
