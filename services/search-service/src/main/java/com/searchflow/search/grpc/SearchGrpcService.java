package com.searchflow.search.grpc;

import com.searchflow.common.model.SearchQuery;
import com.searchflow.common.model.SearchResponse;
import com.searchflow.search.grpc.proto.*;
import com.searchflow.search.service.QueryService;
import io.grpc.stub.StreamObserver;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.devh.boot.grpc.server.service.GrpcService;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@GrpcService
@RequiredArgsConstructor
public class SearchGrpcService extends SearchServiceGrpc.SearchServiceImplBase {

    private final QueryService queryService;

    @Override
    public void search(SearchRequest request, StreamObserver<SearchResponse> responseObserver) {
        log.info("gRPC Search request: query={}, tenantId={}", request.getQuery(), request.getTenantId());

        try {
            SearchQuery query = SearchQuery.builder()
                    .queryString(request.getQuery())
                    .tenantId(request.getTenantId())
                    .fields(request.getFieldsList().isEmpty() ? List.of("title", "content") : request.getFieldsList())
                    .filters(new HashMap<>(request.getFiltersMap()))
                    .sortFields(convertSortFields(request.getSortFieldsList()))
                    .page(request.getPage())
                    .pageSize(request.getPageSize() > 0 ? request.getPageSize() : 20)
                    .facets(request.getFacetsList())
                    .highlight(request.getHighlight())
                    .minScore(request.getMinScore())
                    .build();

            SearchResponse response = queryService.search(query);
            SearchResponse grpcResponse = toGrpcResponse(response);

            responseObserver.onNext(grpcResponse);
            responseObserver.onCompleted();
        } catch (Exception e) {
            log.error("gRPC Search failed", e);
            responseObserver.onError(io.grpc.Status.INTERNAL
                    .withDescription("Search failed: " + e.getMessage())
                    .withCause(e)
                    .asRuntimeException());
        }
    }

    @Override
    public void suggest(SuggestRequest request, StreamObserver<SuggestResponse> responseObserver) {
        log.info("gRPC Suggest request: prefix={}, tenantId={}", request.getPrefix(), request.getTenantId());

        // Simplified suggestion implementation
        List<String> suggestions = List.of();

        SuggestResponse response = SuggestResponse.newBuilder()
                .addAllSuggestions(suggestions)
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    @Override
    public void healthCheck(HealthCheckRequest request, StreamObserver<HealthCheckResponse> responseObserver) {
        HealthCheckResponse response = HealthCheckResponse.newBuilder()
                .status("UP")
                .timestamp(System.currentTimeMillis())
                .build();

        responseObserver.onNext(response);
        responseObserver.onCompleted();
    }

    private List<SearchQuery.SortField> convertSortFields(List<SortField> grpcSortFields) {
        return grpcSortFields.stream()
                .map(sf -> SearchQuery.SortField.builder()
                        .field(sf.getField())
                        .order(sf.getOrder() == SortOrder.ASC
                                ? SearchQuery.SortField.Order.ASC
                                : SearchQuery.SortField.Order.DESC)
                        .build())
                .collect(Collectors.toList());
    }

    private SearchResponse toGrpcResponse(SearchResponse response) {
        SearchResponse.Builder builder = SearchResponse.newBuilder()
                .setTotalHits(response.getTotalHits())
                .setMaxScore(response.getMaxScore())
                .setQueryTimeMs(response.getQueryTimeMs());

        if (response.getResults() != null) {
            for (SearchResponse.SearchResult result : response.getResults()) {
                SearchResult.Builder resultBuilder = SearchResult.newBuilder()
                        .setId(result.getId())
                        .setTenantId(result.getTenantId())
                        .setTitle(result.getTitle() != null ? result.getTitle() : "")
                        .setContent(result.getContent() != null ? result.getContent() : "")
                        .setContentType(result.getContentType() != null ? result.getContentType() : "")
                        .setFileSize(result.getFileSize() != null ? result.getFileSize() : 0)
                        .setScore(result.getScore());

                if (result.getMetadata() != null) {
                    resultBuilder.putAllMetadata(result.getMetadata());
                }

                if (result.getHighlights() != null) {
                    for (var entry : result.getHighlights().entrySet()) {
                        resultBuilder.putHighlights(entry.getKey(),
                                HighlightList.newBuilder().addAllFragments(entry.getValue()).build());
                    }
                }

                builder.addResults(resultBuilder.build());
            }
        }

        if (response.getFacets() != null) {
            for (var entry : response.getFacets().entrySet()) {
                FacetList.Builder facetListBuilder = FacetList.newBuilder();
                for (SearchResponse.FacetEntry facetEntry : entry.getValue()) {
                    facetListBuilder.addEntries(FacetEntry.newBuilder()
                            .setLabel(facetEntry.getLabel())
                            .setCount(facetEntry.getCount())
                            .build());
                }
                builder.putFacets(entry.getKey(), facetListBuilder.build());
            }
        }

        return builder.build();
    }
}
