package com.searchflow.storage;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.searchflow.common.config.ElasticsearchProperties;
import com.searchflow.common.config.KafkaProperties;

@SpringBootApplication(scanBasePackages = {"com.searchflow.storage", "com.searchflow.common"})
@EnableConfigurationProperties({ElasticsearchProperties.class, KafkaProperties.class})
public class StorageServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(StorageServiceApplication.class, args);
    }
}
