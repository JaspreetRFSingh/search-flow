package com.searchflow.common.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "searchflow.elasticsearch")
public class ElasticsearchProperties {

    private List<String> hosts = List.of("http://localhost:9200");
    private String username = "elastic";
    private String password = "";
    private String indexPrefix = "searchflow";
    private int maxConnections = 100;
    private Duration connectionTimeout = Duration.ofSeconds(5);
    private Duration socketTimeout = Duration.ofSeconds(30);
    private boolean sslEnabled = false;
    private String fingerprint;
    private IndexSettings index = new IndexSettings();

    @Getter
    @Setter
    public static class IndexSettings {
        private int numberOfShards = 3;
        private int numberOfReplicas = 1;
        private String refreshInterval = "1s";
        private int maxResultWindow = 10000;
        private AnalysisSettings analysis = new AnalysisSettings();
    }

    @Getter
    @Setter
    public static class AnalysisSettings {
        private AnalyzerSettings analyzer = new AnalyzerSettings();
    }

    @Getter
    @Setter
    public static class AnalyzerSettings {
        private String defaultAnalyzer = "standard";
        private String contentAnalyzer = "content_analyzer";
        private String titleAnalyzer = "title_analyzer";
    }

    public String getDefaultIndexName() {
        return indexPrefix + "-documents";
    }

    public String getTenantIndexName(String tenantId) {
        return indexPrefix + "-" + tenantId + "-documents";
    }
}
