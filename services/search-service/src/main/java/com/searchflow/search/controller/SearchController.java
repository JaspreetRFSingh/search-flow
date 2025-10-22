package com.searchflow.search.controller;

import com.searchflow.common.exception.SearchFlowException;
import com.searchflow.common.model.SearchQuery;
import com.searchflow.common.model.SearchResponse;
import com.searchflow.search.service.QueryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class SearchController {

    private final QueryService queryService;

    @PostMapping
    public ResponseEntity<SearchResponse> search(@Valid @RequestBody SearchQuery query) {
        log.info("Search request: queryString={}, tenantId={}, page={}, size={}",
                query.getQueryString(), query.getTenantId(), query.getPage(), query.getPageSize());

        if (query.getTenantId() == null || query.getTenantId().isBlank()) {
            throw new SearchFlowException(
                    SearchFlowException.ErrorCode.QUERY_PARSING_ERROR,
                    "tenantId is required for search");
        }

        SearchResponse response = queryService.search(query);

        log.info("Search completed: totalHits={}, results={}, queryTimeMs={}",
                response.getTotalHits(), response.getResultCount(), response.getQueryTimeMs());

        return ResponseEntity.ok(response);
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "search-service"
        ));
    }
}
