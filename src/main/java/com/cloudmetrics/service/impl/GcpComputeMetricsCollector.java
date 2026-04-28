package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.ComputeMetrics;
import com.cloudmetrics.service.MetricsCollector;
import com.google.cloud.compute.v1.*;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
public class GcpComputeMetricsCollector implements MetricsCollector<ComputeMetrics> {

    private final InstancesClient instancesClient;
    private final GcpProperties gcpProperties;

    @Override
    @Timed(value = "gcp.compute.collection.time", description = "Time taken to collect compute metrics")
    public List<CloudMetrics> collect() {
        log.info("Starting GCP Compute metrics collection for project: {}", gcpProperties.getProjectId());

        if (!gcpProperties.getCompute().isEnabled()) {
            log.info("Compute metrics collection is disabled");
            return Collections.emptyList();
        }

        try {
            Map<String, ComputeMetrics> zoneMetrics = collectInstancesByZone();
            return convertToCloudMetrics(zoneMetrics);
        } catch (Exception e) {
            log.error("Error collecting compute metrics", e);
            throw new MetricsCollectionException("Failed to collect compute metrics", e);
        }
    }

    private Map<String, ComputeMetrics> collectInstancesByZone() {
        Map<String, ComputeMetrics> metricsMap = new HashMap<>();
        Instant collectionTime = Instant.now();

        List<String> configuredZones = gcpProperties.getZones();
        if (configuredZones != null && !configuredZones.isEmpty()) {
            configuredZones.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(zone -> !zone.isEmpty())
                    .distinct()
                    .forEach(zone -> {
                        InstancesClient.ListPagedResponse response =
                                instancesClient.list(gcpProperties.getProjectId(), zone);

                        List<Instance> instances = new ArrayList<>();
                        response.iterateAll().forEach(instances::add);

                        if (!instances.isEmpty()) {
                            ComputeMetrics metrics = processInstancesInZone(instances, zone, collectionTime);
                            metricsMap.put(zone, metrics);
                            log.debug("Processed {} instances in configured zone {}", instances.size(), zone);
                        } else {
                            log.debug("No instances found in configured zone {}", zone);
                        }
                    });

            log.info("Collected compute metrics from {} configured zones", metricsMap.size());
            return metricsMap;
        }

        // Fallback to aggregated listing when no explicit zones configured
        InstancesClient.AggregatedListPagedResponse response =
                instancesClient.aggregatedList(gcpProperties.getProjectId());

        for (Map.Entry<String, InstancesScopedList> entry : response.iterateAll()) {
            String zonePath = entry.getKey();
            InstancesScopedList scopedList = entry.getValue();

            String zone = extractZoneName(zonePath);

            if (shouldProcessZone(zone) && scopedList.getInstancesCount() > 0) {
                List<Instance> instances = scopedList.getInstancesList();
                ComputeMetrics metrics = processInstancesInZone(instances, zone, collectionTime);
                metricsMap.put(zone, metrics);

                log.debug("Processed {} instances in zone {}", instances.size(), zone);
            }
        }

        log.info("Collected compute metrics from {} zones", metricsMap.size());
        return metricsMap;
    }

    private ComputeMetrics processInstancesInZone(List<Instance> instances, String zone, Instant timestamp) {
        AtomicLong totalCount = new AtomicLong(0);
        AtomicLong runningCount = new AtomicLong(0);
        AtomicLong stoppedCount = new AtomicLong(0);

        instances.forEach(instance -> {
            totalCount.incrementAndGet();
            String status = instance.getStatus();

            if ("RUNNING".equals(status)) {
                runningCount.incrementAndGet();
            } else if ("TERMINATED".equals(status) || "STOPPED".equals(status)) {
                stoppedCount.incrementAndGet();
            }

            log.trace("Instance: {} - Status: {}", instance.getName(), status);
        });

        return ComputeMetrics.builder()
                .totalInstances(totalCount.get())
                .runningInstances(runningCount.get())
                .stoppedInstances(stoppedCount.get())
                .zone(zone)
                .collectedAt(timestamp)
                .build();
    }

    private List<CloudMetrics> convertToCloudMetrics(Map<String, ComputeMetrics> zoneMetrics) {
        List<CloudMetrics> cloudMetrics = new ArrayList<>();

        zoneMetrics.forEach((zone, metrics) -> {
            Map<String, String> labels = Map.of(
                    "zone", zone,
                    "project", gcpProperties.getProjectId(),
                    "cloud", "gcp"
            );

            // Total instances metric
            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("gcp_compute_instances_total")
                    .value((double) metrics.getTotalInstances())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());

            // Running instances metric
            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("gcp_compute_instances_running")
                    .value((double) metrics.getRunningInstances())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());

            // Stopped instances metric
            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("gcp_compute_instances_stopped")
                    .value((double) metrics.getStoppedInstances())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());

            log.debug("Created {} metrics for zone {}", 3, zone);
        });

        return cloudMetrics;
    }

    private String extractZoneName(String fullZonePath) {
        if (fullZonePath == null || fullZonePath.isEmpty()) {
            return "unknown";
        }

        if (fullZonePath.contains("/zones/")) {
            String[] parts = fullZonePath.split("/");
            return parts[parts.length - 1];
        }

        if (fullZonePath.contains("zones/")) {
            return fullZonePath.substring(fullZonePath.indexOf("zones/") + "zones/".length());
        }

        if (fullZonePath.contains("/")) {
            String[] parts = fullZonePath.split("/");
            return parts[parts.length - 1];
        }

        return fullZonePath;
    }

    private boolean shouldProcessZone(String zone) {
        // If no zones configured, process all
        if (gcpProperties.getZones() == null || gcpProperties.getZones().isEmpty()) {
            return true;
        }
        // Only process configured zones
        return gcpProperties.getZones().contains(zone);
    }

    @Override
    public String getCollectorName() {
        return "GCP-Compute-Collector";
    }
}
