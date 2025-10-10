package com.searchflow.search.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import com.searchflow.common.config.ElasticsearchProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpHost;
import org.apache.http.auth.AuthScope;
import org.apache.http.auth.UsernamePasswordCredentials;
import org.apache.http.impl.client.BasicCredentialsProvider;
import org.elasticsearch.client.RestClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.List;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class ElasticsearchConfig {

    private final ElasticsearchProperties esProperties;

    @Bean
    public RestClient restClient() {
        log.info("Initializing Elasticsearch REST client with hosts: {}", esProperties.getHosts());

        List<HttpHost> hosts = esProperties.getHosts().stream()
                .map(HttpHost::create)
                .toList();

        BasicCredentialsProvider credentialsProvider = new BasicCredentialsProvider();
        credentialsProvider.setCredentials(
                AuthScope.ANY,
                new UsernamePasswordCredentials(esProperties.getUsername(), esProperties.getPassword()));

        return RestClient.builder(hosts.toArray(new HttpHost[0]))
                .setHttpClientConfigCallback(httpClientBuilder -> {
                    httpClientBuilder
                            .setDefaultCredentialsProvider(credentialsProvider)
                            .setMaxConnTotal(esProperties.getMaxConnections())
                            .setMaxConnPerRoute(esProperties.getMaxConnections())
                            .setKeepAliveStrategy((response, context) -> Duration.ofMinutes(3).toMillis());
                    return httpClientBuilder;
                })
                .setRequestConfigCallback(requestConfigBuilder -> {
                    requestConfigBuilder
                            .setConnectTimeout(Math.toIntExact(esProperties.getConnectionTimeout().toMillis()))
                            .setSocketTimeout(Math.toIntExact(esProperties.getSocketTimeout().toMillis()));
                    return requestConfigBuilder;
                })
                .build();
    }

    @Bean
    public ElasticsearchClient elasticsearchClient(RestClient restClient) {
        log.info("Initializing Elasticsearch Java client");

        RestClientTransport transport = new RestClientTransport(restClient, new JacksonJsonpMapper());
        return new ElasticsearchClient(transport);
    }

    @Bean(destroyMethod = "close")
    public RestClient restClientForClose(RestClient restClient) {
        return restClient;
    }
}
