package com.cloudmetrics.controller;

import com.cloudmetrics.domain.CloudProvider;
import com.cloudmetrics.domain.MetricServiceType;
import com.cloudmetrics.service.CloudMetricsQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/metrics")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class MetricsController {

    private final CloudMetricsQueryService metricsQueryService;

    @GetMapping("/all")
    public ResponseEntity<Map<String, Object>> getAllMetrics() {
        return ResponseEntity.ok(ApiResponseFactory.metrics(metricsQueryService.collectAll()));
    }

    @GetMapping("/{provider:gcp|azure|aws}")
    public ResponseEntity<Map<String, Object>> getProviderMetrics(@PathVariable String provider) {
        return ResponseEntity.ok(ApiResponseFactory.groupedMetrics(
                metricsQueryService.collectByProvider(CloudProvider.fromId(provider))));
    }

    @GetMapping("/{provider:gcp|azure|aws}/{service:compute|storage|network|databases|loadbalancers|storage-buckets}")
    public ResponseEntity<Map<String, Object>> getProviderServiceMetrics(
            @PathVariable String provider,
            @PathVariable String service
    ) {
        return ResponseEntity.ok(ApiResponseFactory.metrics(metricsQueryService.collectByProviderAndService(
                CloudProvider.fromId(provider),
                toServiceType(provider, service)
        )));
    }

    private MetricServiceType toServiceType(String provider, String service) {
        return switch (service) {
            case "databases" -> MetricServiceType.DATABASE;
            case "loadbalancers" -> MetricServiceType.LOAD_BALANCER;
            case "storage-buckets" -> CloudProvider.AZURE.getId().equalsIgnoreCase(provider)
                    ? MetricServiceType.STORAGE
                    : MetricServiceType.STORAGE_BUCKET;
            case "storage" -> MetricServiceType.DISK;
            default -> MetricServiceType.fromId(service);
        };
    }
}
