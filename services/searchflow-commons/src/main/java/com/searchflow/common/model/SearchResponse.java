package com.searchflow.common.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class SearchResponse {

    private Long totalHits;
    private Double maxScore;
    private List<SearchResult> results;
    private Map<String, List<FacetEntry>> facets;
    private Long queryTimeMs;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SearchResult {
        private String id;
        private String tenantId;
        private String title;
        private String content;
        private String contentType;
        private Long fileSize;
        private Double score;
        private Map<String, String> metadata;
        private Map<String, List<String>> highlights;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FacetEntry {
        private String label;
        private Long count;

        public static FacetEntry of(String label, Long count) {
            return FacetEntry.builder()
                    .label(label)
                    .count(count)
                    .build();
        }
    }

    public boolean isEmpty() {
        return totalHits == null || totalHits == 0;
    }

    public int getResultCount() {
        return results != null ? results.size() : 0;
    }
}
