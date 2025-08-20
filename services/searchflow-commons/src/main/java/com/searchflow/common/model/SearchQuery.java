package com.searchflow.common.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
public class SearchQuery {

    private String queryString;

    @Builder.Default
    private List<String> fields = List.of("title", "content");

    @Builder.Default
    private Map<String, String> filters = Map.of();

    @Builder.Default
    private List<SortField> sortFields = List.of();

    @Builder.Default
    @Min(0)
    private Integer page = 0;

    @Builder.Default
    @Min(1)
    @Max(100)
    private Integer pageSize = 20;

    @Builder.Default
    private List<String> facets = List.of();

    @Builder.Default
    private Boolean highlight = false;

    @Builder.Default
    private Double minScore = 0.0;

    private String tenantId;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SortField {
        private String field;
        @Builder.Default
        private Order order = Order.DESC;

        public enum Order {
            ASC, DESC
        }
    }
}
