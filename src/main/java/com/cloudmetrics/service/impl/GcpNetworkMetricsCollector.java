package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.NetworkMetrics;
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
public class GcpNetworkMetricsCollector implements MetricsCollector<NetworkMetrics> {

    private final NetworksClient networksClient;
    private final GcpProperties gcpProperties;

    @Override
    @Timed(value = "gcp.network.collection.time", description = "Time taken to collect network metrics")
    public List<CloudMetrics> collect() {
        log.info("Starting GCP Network metrics collection for project: {}", gcpProperties.getProjectId());

        try {
            NetworkMetrics metrics = collectNetworkResources();
            return convertToCloudMetrics(metrics);
        } catch (Exception e) {
            log.error("Error collecting network metrics", e);
            throw new MetricsCollectionException("Failed to collect network metrics", e);
        }
    }

    private NetworkMetrics collectNetworkResources() {
        Instant collectionTime = Instant.now();
        long totalVpcs = 0;
        long totalSubnets = 0;
        long totalFirewallRules = 0;

        try {
            NetworksClient.ListPagedResponse response = networksClient.list(gcpProperties.getProjectId());
            
            for (Network network : response.iterateAll()) {
                totalVpcs++;
                // Count subnets from subnetworks list
                totalSubnets += network.getSubnetworksCount();
                // Note: Firewall policies are separate resources, not directly on network
            }
        } catch (Exception e) {
            log.warn("Error listing networks, may not have permissions", e);
        }

        return NetworkMetrics.builder()
                .totalVpcs(totalVpcs)
                .totalSubnets(totalSubnets)
                .totalFirewallRules(totalFirewallRules)
                .region("global")
                .collectedAt(collectionTime)
                .build();
    }

    private List<CloudMetrics> convertToCloudMetrics(NetworkMetrics metrics) {
        List<CloudMetrics> cloudMetrics = new ArrayList<>();

        Map<String, String> labels = Map.of(
                "region", metrics.getRegion(),
                "project", gcpProperties.getProjectId(),
                "cloud", "gcp"
        );

        cloudMetrics.add(CloudMetrics.builder()
                .metricType("gcp_network_vpc_count")
                .value((double) metrics.getTotalVpcs())
                .labels(labels)
                .timestamp(metrics.getCollectedAt())
                .unit("count")
                .build());

        cloudMetrics.add(CloudMetrics.builder()
                .metricType("gcp_network_subnet_count")
                .value((double) metrics.getTotalSubnets())
                .labels(labels)
                .timestamp(metrics.getCollectedAt())
                .unit("count")
                .build());

        cloudMetrics.add(CloudMetrics.builder()
                .metricType("gcp_network_firewall_rules_count")
                .value((double) metrics.getTotalFirewallRules())
                .labels(labels)
                .timestamp(metrics.getCollectedAt())
                .unit("count")
                .build());

        return cloudMetrics;
    }

    @Override
    public String getCollectorName() {
        return "GCP-Network-Collector";
    }
}

