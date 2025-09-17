package com.searchflow.storage.config;

import io.minio.MinioClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class MinioConfig {

    @Value("${searchflow.minio.endpoint:http://localhost:9000}")
    private String endpoint;

    @Value("${searchflow.minio.access-key:searchflow}")
    private String accessKey;

    @Value("${searchflow.minio.secret-key:searchflow_secret}")
    private String secretKey;

    @Bean
    public MinioClient minioClient() {
        log.info("Initializing MinIO client at {}", endpoint);
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
    }
}
