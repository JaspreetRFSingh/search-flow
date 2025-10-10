package com.searchflow.search;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.searchflow.common.config.ElasticsearchProperties;
import com.searchflow.common.config.KafkaProperties;

@SpringBootApplication(scanBasePackages = {"com.searchflow.search", "com.searchflow.ingestion", "com.searchflow.common"})
@EnableConfigurationProperties({ElasticsearchProperties.class, KafkaProperties.class})
public class SearchServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(SearchServiceApplication.class, args);
    }
}
