package com.searchflow.observability;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import com.searchflow.common.config.KafkaProperties;

@SpringBootApplication(scanBasePackages = {"com.searchflow.observability", "com.searchflow.common"})
@EnableConfigurationProperties({KafkaProperties.class})
public class ObservabilityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(ObservabilityServiceApplication.class, args);
    }
}
