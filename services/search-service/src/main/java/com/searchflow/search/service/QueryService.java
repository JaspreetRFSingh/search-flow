package com.searchflow.search.service;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MultiMatchQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermQuery;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.elasticsearch.core.search.Highlight;
import co.elastic.clients.elasticsearch.core.search.HighlightField;
import co.elastic.clients.json.JsonData;
import com.searchflow.common.config.ElasticsearchProperties;
import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.SearchQuery;
import com.searchflow.common.model.SearchResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class QueryService {

    private final ElasticsearchClient elasticsearchClient;
    private final ElasticsearchProperties esProperties;
    private final RelevanceTuner relevanceTuner;

    public SearchResponse search(SearchQuery query) {
        log.debug("Executing search: queryString={}, tenantId={}, page={}, size={}",
                query.getQueryString(), query.getTenantId(), query.getPage(), query.getPageSize());

        long startTime = System.currentTimeMillis();

        try {
            String indexName = esProperties.getTenantIndexName(query.getTenantId());

            SearchRequest request = buildSearchRequest(query, indexName);
            SearchResponse<Map> response = elasticsearchClient.search(request, Map.class);

            long queryTimeMs = System.currentTimeMillis() - startTime;

            return toSearchResponse(response, queryTimeMs);
        } catch (IOException e) {
            log.error("Search query failed: {}", query.getQueryString(), e);
            throw new SearchFlowException(SearchFlowException.ErrorCode.SEARCH_FAILED,
                    "Search query failed", e);
        }
    }

    private SearchRequest buildSearchRequest(SearchQuery query, String indexName) {
        BoolQuery.Builder boolQuery = new BoolQuery.Builder();

        // Build the main query
        if (query.getQueryString() != null && !query.getQueryString().isBlank()) {
            Query textQuery = buildTextQuery(query);
            boolQuery.must(textQuery);
        }

        // Add filters
        for (Map.Entry<String, String> filter : query.getFilters().entrySet()) {
            boolQuery.filter(f -> f.term(TermQuery.of(t -> t
                    .field(filter.getKey())
                    .value(filter.getValue())
            )));
        }

        // Add tenant filter
        boolQuery.filter(f -> f.term(TermQuery.of(t -> t
                .field("tenantId")
                .value(query.getTenantId())
        )));

        // Build highlight configuration
        Highlight highlight = null;
        if (Boolean.TRUE.equals(query.getHighlight())) {
            highlight = Highlight.of(h -> h
                    .fields("title", HighlightField.of(hf -> hf
                            .preTags("<em>")
                            .postTags("</em>")
                            .numberOfFragments(3)
                            .fragmentSize(150)
                    ))
                    .fields("content", HighlightField.of(hf -> hf
                            .preTags("<em>")
                            .postTags("</em>")
                            .numberOfFragments(3)
                            .fragmentSize(200)
                    ))
            );
        }

        // Build sort configuration
        List<co.elastic.clients.elasticsearch._types.SortOptions> sortOptions = new ArrayList<>();
        if (query.getSortFields() != null && !query.getSortFields().isEmpty()) {
            for (SearchQuery.SortField sortField : query.getSortFields()) {
                SortOrder order = sortField.getOrder() == SearchQuery.SortField.Order.ASC
                        ? SortOrder.Asc : SortOrder.Desc;
                sortOptions.add(co.elastic.clients.elasticsearch._types.SortOptions.of(s -> s
                        .field(f -> f.field(sortField.getField()).order(order))
                ));
            }
        } else {
            // Default sort by relevance score
            sortOptions.add(co.elastic.clients.elasticsearch._types.SortOptions.of(s -> s
                    .score(sc -> sc.order(SortOrder.Desc))
            ));
        }

        int from = query.getPage() * query.getPageSize();

        return SearchRequest.of(s -> s
                .index(indexName)
                .query(boolQuery.build().toQuery())
                .from(from)
                .size(query.getPageSize())
                .highlight(highlight)
                .sort(sortOptions)
                .trackTotalHits(t -> t.enabled(true))
                .minScore(query.getMinScore())
                .aggregations(buildAggregations(query))
        );
    }

    private Query buildTextQuery(SearchQuery query) {
        if (query.getFields().size() == 1) {
            return MatchQuery.of(m -> m
                    .field(query.getFields().get(0))
                    .query(query.getQueryString())
                    .fuzziness("AUTO")
            ).toQuery();
        }

        // Build field boosts from relevance tuner
        Map<String, Float> fieldBoosts = relevanceTuner.getFieldBoosts();
        List<String> boostedFields = new ArrayList<>();
        for (String field : query.getFields()) {
            float boost = fieldBoosts.getOrDefault(field, 1.0f);
            boostedFields.add(field + "^" + boost);
        }

        return MultiMatchQuery.of(m -> m
                .query(query.getQueryString())
                .fields(boostedFields)
                .type(co.elastic.clients.elasticsearch._types.TextQueryType.BestFields)
                .fuzziness("AUTO")
        ).toQuery();
    }

    private Map<String, co.elastic.clients.elasticsearch._types.aggregations.Aggregation> buildAggregations(SearchQuery query) {
        Map<String, co.elastic.clients.elasticsearch._types.aggregations.Aggregation> aggs = new HashMap<>();

        if (query.getFacets() != null) {
            for (String facet : query.getFacets()) {
                aggs.put(facet, co.elastic.clients.elasticsearch._types.aggregations.Aggregation.of(a -> a
                        .terms(t -> t.field(facet).size(20))
                ));
            }
        }

        return aggs;
    }

    private SearchResponse toSearchResponse(SearchResponse<Map> esResponse, long queryTimeMs) {
        List<SearchResponse.SearchResult> results = new ArrayList<>();

        for (Hit<Map> hit : esResponse.hits().hits()) {
            Map<String, Object> source = hit.source();
            if (source == null) continue;

            SearchResponse.SearchResult result = SearchResponse.SearchResult.builder()
                    .id(getStringValue(source, "id"))
                    .tenantId(getStringValue(source, "tenantId"))
                    .title(getStringValue(source, "title"))
                    .content(getStringValue(source, "content"))
                    .contentType(getStringValue(source, "contentType"))
                    .fileSize(getLongValue(source, "fileSize"))
                    .score(hit.score() != null ? hit.score() : 0.0)
                    .metadata(getMapValue(source, "metadata"))
                    .highlights(convertHighlights(hit.highlight()))
                    .build();

            results.add(result);
        }

        // Convert facets
        Map<String, List<SearchResponse.FacetEntry>> facets = new HashMap<>();
        for (var entry : esResponse.aggregations().entrySet()) {
            List<SearchResponse.FacetEntry> facetEntries = new ArrayList<>();
            var buckets = entry.getValue().sterms().buckets();
            if (buckets.isArray()) {
                for (var bucket : buckets.array()) {
                    facetEntries.add(SearchResponse.FacetEntry.of(bucket.key().stringValue(), bucket.docCount()));
                }
            }
            facets.put(entry.getKey(), facetEntries);
        }

        long totalHits = esResponse.hits().total() != null ? esResponse.hits().total().value() : 0;
        double maxScore = esResponse.hits().maxScore() != null ? esResponse.hits().maxScore() : 0.0;

        return SearchResponse.builder()
                .totalHits(totalHits)
                .maxScore(maxScore)
                .results(results)
                .facets(facets.isEmpty() ? null : facets)
                .queryTimeMs(queryTimeMs)
                .build();
    }

    private Map<String, List<String>> convertHighlights(List<String> highlightList) {
        // Simplified - in real implementation, parse the highlight fields from ES response
        Map<String, List<String>> highlights = new HashMap<>();
        if (highlightList != null) {
            highlights.put("content", highlightList);
        }
        return highlights;
    }

    private String getStringValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value != null ? value.toString() : null;
    }

    private Long getLongValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> getMapValue(Map<String, Object> map, String key) {
        Object value = map.get(key);
        if (value instanceof Map) {
            return (Map<String, String>) value;
        }
        return Map.of();
    }
}
