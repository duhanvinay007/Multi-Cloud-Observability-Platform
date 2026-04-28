package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.LoadBalancerMetrics;
import com.cloudmetrics.service.MetricsCollector;
import com.google.cloud.compute.v1.*;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class GcpLoadBalancerMetricsCollector implements MetricsCollector<LoadBalancerMetrics> {

    private final ForwardingRulesClient forwardingRulesClient;
    private final GcpProperties gcpProperties;

    @Override
    @Timed(value = "gcp.loadbalancer.collection.time", description = "Time taken to collect load balancer metrics")
    public List<CloudMetrics> collect() {
        log.info("Starting GCP Load Balancer metrics collection for project: {}", gcpProperties.getProjectId());

        try {
            Map<String, LoadBalancerMetrics> regionMetrics = collectLoadBalancersByRegion();
            return convertToCloudMetrics(regionMetrics);
        } catch (Exception e) {
            log.error("Error collecting load balancer metrics", e);
            throw new MetricsCollectionException("Failed to collect load balancer metrics", e);
        }
    }

    private Map<String, LoadBalancerMetrics> collectLoadBalancersByRegion() {
        Map<String, LoadBalancerMetrics> metricsMap = new HashMap<>();
        Instant collectionTime = Instant.now();

        try {
            ForwardingRulesClient.AggregatedListPagedResponse response =
                    forwardingRulesClient.aggregatedList(gcpProperties.getProjectId());

            for (Map.Entry<String, ForwardingRulesScopedList> entry : response.iterateAll()) {
                String regionPath = entry.getKey();
                ForwardingRulesScopedList scopedList = entry.getValue();

                String region = extractRegionName(regionPath);
                int lbCount = scopedList.getForwardingRulesCount();

                if (lbCount > 0) {
                    // Count all as active since ForwardingRule doesn't have status field
                    long activeCount = lbCount;

                    LoadBalancerMetrics metrics = LoadBalancerMetrics.builder()
                            .totalLoadBalancers(lbCount)
                            .activeLoadBalancers(activeCount)
                            .region(region)
                            .loadBalancerType("HTTP/HTTPS")
                            .collectedAt(collectionTime)
                            .build();

                    metricsMap.put(region, metrics);
                    log.debug("Processed {} load balancers in region {}", lbCount, region);
                }
            }
        } catch (Exception e) {
            log.warn("Error collecting load balancers, may not have permissions", e);
        }

        log.info("Collected load balancer metrics from {} regions", metricsMap.size());
        return metricsMap;
    }

    private List<CloudMetrics> convertToCloudMetrics(Map<String, LoadBalancerMetrics> regionMetrics) {
        List<CloudMetrics> cloudMetrics = new ArrayList<>();

        regionMetrics.forEach((region, metrics) -> {
            Map<String, String> labels = Map.of(
                    "region", region,
                    "project", gcpProperties.getProjectId(),
                    "cloud", "gcp",
                    "type", metrics.getLoadBalancerType()
            );

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("gcp_loadbalancer_total")
                    .value((double) metrics.getTotalLoadBalancers())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("gcp_loadbalancer_active")
                    .value((double) metrics.getActiveLoadBalancers())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());
        });

        return cloudMetrics;
    }

    private String extractRegionName(String fullRegionPath) {
        if (fullRegionPath == null || fullRegionPath.isEmpty()) {
            return "unknown";
        }
        if (fullRegionPath.contains("/regions/")) {
            String[] parts = fullRegionPath.split("/");
            return parts[parts.length - 1];
        }
        if (fullRegionPath.contains("regions/")) {
            return fullRegionPath.substring(fullRegionPath.indexOf("regions/") + "regions/".length());
        }
        return fullRegionPath;
    }

    @Override
    public String getCollectorName() {
        return "GCP-LoadBalancer-Collector";
    }
}

