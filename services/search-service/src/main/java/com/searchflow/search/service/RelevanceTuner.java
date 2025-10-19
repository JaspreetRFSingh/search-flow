package com.searchflow.search.service;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class RelevanceTuner {

    @Getter
    private final Map<String, Float> fieldBoosts = new ConcurrentHashMap<>();

    private final Map<String, AnalyzerConfig> analyzerConfigs = new ConcurrentHashMap<>();

    public RelevanceTuner() {
        // Default field boosts
        fieldBoosts.put("title", 3.0f);
        fieldBoosts.put("content", 1.0f);
        fieldBoosts.put("metadata.tags", 2.0f);
        fieldBoosts.put("metadata.author", 1.5f);

        // Default analyzer configs
        analyzerConfigs.put("content_analyzer", new AnalyzerConfig(
                "content_analyzer",
                "standard",
                new String[]{"lowercase", "stop", "snowball"},
                new String[]{"asciifolding"}
        ));

        analyzerConfigs.put("title_analyzer", new AnalyzerConfig(
                "title_analyzer",
                "standard",
                new String[]{"lowercase"},
                new String[]{"asciifolding"}
        ));
    }

    public void setFieldBoost(String field, float boost) {
        log.info("Setting field boost: field={}, boost={}", field, boost);
        fieldBoosts.put(field, boost);
    }

    public float getFieldBoost(String field) {
        return fieldBoosts.getOrDefault(field, 1.0f);
    }

    public void resetFieldBoosts() {
        fieldBoosts.clear();
        fieldBoosts.put("title", 3.0f);
        fieldBoosts.put("content", 1.0f);
        fieldBoosts.put("metadata.tags", 2.0f);
        fieldBoosts.put("metadata.author", 1.5f);
    }

    public Map<String, AnalyzerConfig> getAnalyzerConfigs() {
        return Map.copyOf(analyzerConfigs);
    }

    public AnalyzerConfig getAnalyzerConfig(String name) {
        return analyzerConfigs.get(name);
    }

    public void addAnalyzerConfig(AnalyzerConfig config) {
        log.info("Adding analyzer config: name={}", config.getName());
        analyzerConfigs.put(config.getName(), config);
    }

    public record AnalyzerConfig(
            String name,
            String tokenizer,
            String[] filters,
            String[] charFilters
    ) {
        public AnalyzerConfig {
            if (filters == null) filters = new String[0];
            if (charFilters == null) charFilters = new String[0];
        }
    }
}
