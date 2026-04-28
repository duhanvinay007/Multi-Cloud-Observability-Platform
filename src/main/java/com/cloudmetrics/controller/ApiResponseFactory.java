package com.cloudmetrics.controller;

import com.cloudmetrics.domain.CloudMetrics;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class ApiResponseFactory {

    private ApiResponseFactory() {
    }

    static Map<String, Object> metrics(List<CloudMetrics> metrics) {
        return Map.of(
                "metrics", metrics,
                "totalCount", metrics.size(),
                "timestamp", new Date()
        );
    }

    static Map<String, Object> groupedMetrics(List<CloudMetrics> metrics) {
        Map<String, List<CloudMetrics>> groupedByType = metrics.stream()
                .collect(Collectors.groupingBy(CloudMetrics::getMetricType));

        return Map.of(
                "metrics", metrics,
                "totalCount", metrics.size(),
                "timestamp", new Date(),
                "groupedByType", groupedByType
        );
    }

    static Map<String, Object> list(String key, List<?> items) {
        return Map.of(
                key, items,
                "totalCount", items.size(),
                "timestamp", new Date()
        );
    }

    static Map<String, Object> unavailable(String message) {
        return Map.of("error", message, "timestamp", new Date());
    }

    static Map<String, Object> listError(String key, String message) {
        return Map.of(
                key, List.of(),
                "totalCount", 0,
                "timestamp", new Date(),
                "error", message
        );
    }
}
