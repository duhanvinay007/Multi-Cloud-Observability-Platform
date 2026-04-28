package com.cloudmetrics.controller;

import com.cloudmetrics.domain.CloudProvider;
import com.cloudmetrics.domain.MetricServiceType;
import com.cloudmetrics.domain.cost.CostResponse;
import com.cloudmetrics.domain.cost.CostSummary;
import com.cloudmetrics.service.CloudMetricsQueryService;
import com.cloudmetrics.service.CostQueryService;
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
public class CostController {

    private final CloudMetricsQueryService metricsQueryService;
    private final CostQueryService costQueryService;

    @GetMapping("/costs")
    public ResponseEntity<Map<String, Object>> getCostMetrics() {
        return ResponseEntity.ok(ApiResponseFactory.metrics(metricsQueryService.collectByService(MetricServiceType.COST)));
    }

    @GetMapping("/cost/summary")
    public ResponseEntity<CostResponse> getCostSummary() {
        return ResponseEntity.ok(costQueryService.getSummary());
    }

    @GetMapping("/cost/{provider:gcp|azure|aws}")
    public ResponseEntity<CostSummary> getProviderCost(@PathVariable String provider) {
        return costQueryService.getProviderCost(CloudProvider.fromId(provider));
    }
}
