package com.searchflow.search.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.mapping.Property;
import co.elastic.clients.elasticsearch._types.mapping.TextProperty;
import co.elastic.clients.elasticsearch._types.mapping.KeywordProperty;
import co.elastic.clients.elasticsearch._types.mapping.IntegerNumberProperty;
import co.elastic.clients.elasticsearch._types.mapping.DateProperty;
import co.elastic.clients.elasticsearch.core.BulkRequest;
import co.elastic.clients.elasticsearch.core.BulkResponse;
import co.elastic.clients.elasticsearch.core.DeleteRequest;
import co.elastic.clients.elasticsearch.core.DeleteResponse;
import co.elastic.clients.elasticsearch.core.IndexRequest;
import co.elastic.clients.elasticsearch.core.IndexResponse;
import co.elastic.clients.elasticsearch.core.UpdateRequest;
import co.elastic.clients.elasticsearch.core.UpdateResponse;
import co.elastic.clients.elasticsearch.indices.CreateIndexRequest;
import co.elastic.clients.elasticsearch.indices.GetMappingResponse;
import com.searchflow.common.config.ElasticsearchProperties;
import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.Document;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentIndexingService {

    private final ElasticsearchClient elasticsearchClient;
    private final ElasticsearchProperties esProperties;

    public void initializeIndex() {
        String indexName = esProperties.getDefaultIndexName();
        try {
            boolean exists = elasticsearchClient.indices().exists(idx -> idx.index(indexName)).value();
            if (!exists) {
                createIndex(indexName);
                log.info("Created Elasticsearch index: {}", indexName);
            } else {
                log.info("Elasticsearch index already exists: {}", indexName);
            }
        } catch (IOException e) {
            log.error("Failed to check/create index: {}", indexName, e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.SEARCH_FAILED,
                    "Failed to initialize Elasticsearch index", e);
        }
    }

    public void createIndex(String indexName) throws IOException {
        ElasticsearchProperties.IndexSettings settings = esProperties.getIndex();

        elasticsearchClient.indices().create(CreateIndexRequest.of(c -> c
                .index(indexName)
                .settings(s -> s
                        .numberOfShards(String.valueOf(settings.getNumberOfShards()))
                        .numberOfReplicas(String.valueOf(settings.getNumberOfReplicas()))
                        .refreshInterval(settings.getRefreshInterval())
                )
                .mappings(m -> m
                        .properties("id", Property.of(p -> p.keyword(KeywordProperty.of(k -> k))))
                        .properties("tenantId", Property.of(p -> p.keyword(KeywordProperty.of(k -> k))))
                        .properties("title", Property.of(p -> p.text(TextProperty.of(t -> t
                                .analyzer(esProperties.getIndex().getAnalysis().getAnalyzer().getTitleAnalyzer())
                                .fields("keyword", Property.of(fp -> fp.keyword(KeywordProperty.of(k -> k))))
                        ))))
                        .properties("content", Property.of(p -> p.text(TextProperty.of(t -> t
                                .analyzer(esProperties.getIndex().getAnalysis().getAnalyzer().getContentAnalyzer())
                                .fields("keyword", Property.of(fp -> fp.keyword(KeywordProperty.of(k -> k))))
                        ))))
                        .properties("contentType", Property.of(p -> p.keyword(KeywordProperty.of(k -> k))))
                        .properties("fileSize", Property.of(p -> p.integer(IntegerNumberProperty.of(i -> i))))
                        .properties("status", Property.of(p -> p.keyword(KeywordProperty.of(k -> k))))
                        .properties("version", Property.of(p -> p.integer(IntegerNumberProperty.of(i -> i))))
                        .properties("createdAt", Property.of(p -> p.date(DateProperty.of(d -> d.format("strict_date_optional_time||epoch_millis")))))
                        .properties("updatedAt", Property.of(p -> p.date(DateProperty.of(d -> d.format("strict_date_optional_time||epoch_millis")))))
                        .properties("indexedAt", Property.of(p -> p.date(DateProperty.of(d -> d.format("strict_date_optional_time||epoch_millis")))))
                )
        ));
    }

    public void indexDocument(Document document) {
        log.debug("Indexing document in Elasticsearch: id={}", document.getId());

        try {
            String indexName = getIndexName(document.getTenantId());
            Map<String, Object> docMap = toMap(document);

            IndexResponse response = elasticsearchClient.index(IndexRequest.of(i -> i
                    .index(indexName)
                    .id(document.getId())
                    .document(docMap)
            ));

            log.info("Document indexed: id={}, result={}, version={}",
                    document.getId(), response.result(), response.version());
        } catch (IOException e) {
            log.error("Failed to index document: id={}", document.getId(), e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.SEARCH_FAILED,
                    "Failed to index document: " + document.getId(), e);
        }
    }

    public void updateDocument(Document document) {
        log.debug("Updating document in Elasticsearch: id={}", document.getId());

        try {
            String indexName = getIndexName(document.getTenantId());
            Map<String, Object> docMap = toMap(document);

            UpdateResponse<Map> response = elasticsearchClient.update(UpdateRequest.of(u -> u
                    .index(indexName)
                    .id(document.getId())
                    .doc(docMap)
            ), Map.class);

            log.info("Document updated: id={}, result={}", document.getId(), response.result());
        } catch (IOException e) {
            log.error("Failed to update document: id={}", document.getId(), e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.SEARCH_FAILED,
                    "Failed to update document: " + document.getId(), e);
        }
    }

    public void deleteDocument(String documentId, String tenantId) {
        log.debug("Deleting document from Elasticsearch: id={}", documentId);

        try {
            String indexName = getIndexName(tenantId);

            DeleteResponse response = elasticsearchClient.delete(DeleteRequest.of(d -> d
                    .index(indexName)
                    .id(documentId)
            ));

            log.info("Document deleted: id={}, result={}", documentId, response.result());
        } catch (IOException e) {
            log.error("Failed to delete document: id={}", documentId, e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.SEARCH_FAILED,
                    "Failed to delete document: " + documentId, e);
        }
    }

    public void bulkIndexDocuments(List<Document> documents) {
        log.debug("Bulk indexing {} documents in Elasticsearch", documents.size());

        try {
            BulkRequest.Builder bulkBuilder = new BulkRequest.Builder();

            for (Document doc : documents) {
                String indexName = getIndexName(doc.getTenantId());
                Map<String, Object> docMap = toMap(doc);

                bulkBuilder.operations(op -> op
                        .index(idx -> idx
                                .index(indexName)
                                .id(doc.getId())
                                .document(docMap)
                        )
                );
            }

            BulkResponse response = elasticsearchClient.bulk(bulkBuilder.build());

            if (response.errors()) {
                response.items().stream()
                        .filter(item -> item.error() != null)
                        .forEach(item -> log.error("Bulk indexing error for doc {}: {}",
                                item.id(), item.error().reason()));
            }

            log.info("Bulk indexing completed: total={}, errors={}",
                    documents.size(), response.errors() ? response.items().stream()
                            .filter(item -> item.error() != null).count() : 0);
        } catch (IOException e) {
            log.error("Failed to bulk index documents", e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.SEARCH_FAILED,
                    "Failed to bulk index documents", e);
        }
    }

    public GetMappingResponse getMapping(String indexName) throws IOException {
        return elasticsearchClient.indices().getMapping(m -> m.index(indexName));
    }

    private String getIndexName(String tenantId) {
        return esProperties.getTenantIndexName(tenantId);
    }

    private Map<String, Object> toMap(Document document) {
        return Map.of(
                "id", document.getId(),
                "tenantId", document.getTenantId(),
                "title", document.getTitle() != null ? document.getTitle() : "",
                "content", document.getContent() != null ? document.getContent() : "",
                "contentType", document.getContentType() != null ? document.getContentType() : "",
                "fileSize", document.getFileSize() != null ? document.getFileSize() : 0L,
                "status", document.getStatus().name(),
                "version", document.getVersion(),
                "metadata", document.getMetadata() != null ? document.getMetadata() : Map.of(),
                "createdAt", document.getCreatedAt() != null ? document.getCreatedAt().toString() : null,
                "updatedAt", document.getUpdatedAt() != null ? document.getUpdatedAt().toString() : null,
                "indexedAt", document.getIndexedAt() != null ? document.getIndexedAt().toString() : Instant.now().toString()
        );
    }
}
