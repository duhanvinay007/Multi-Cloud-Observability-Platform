package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.DiskMetrics;
import com.cloudmetrics.service.MetricsCollector;
import com.google.cloud.compute.v1.Disk;
import com.google.cloud.compute.v1.DisksClient;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class GcpDiskMetricsCollector implements MetricsCollector<DiskMetrics> {

    private final DisksClient disksClient;
    private final GcpProperties gcpProperties;

    @Override
    @Timed(value = "gcp.disk.collection.time", description = "Time taken to collect disk metrics")
    public List<CloudMetrics> collect() {
        log.info("Starting GCP Disk metrics collection for project: {}", gcpProperties.getProjectId());

        if (!gcpProperties.getStorage().isEnabled()) {
            log.info("Storage metrics collection is disabled");
            return Collections.emptyList();
        }

        try {
            Map<String, Map<String, DiskMetrics>> metrics = collectDisksByZoneAndType();
            return convertToCloudMetrics(metrics);
        } catch (Exception e) {
            log.error("Error collecting disk metrics", e);
            throw new MetricsCollectionException("Failed to collect disk metrics", e);
        }
    }

    private Map<String, Map<String, DiskMetrics>> collectDisksByZoneAndType() {
        Map<String, Map<String, DiskMetrics>> metricsMap = new HashMap<>();
        Instant collectionTime = Instant.now();

        List<String> configuredZones = gcpProperties.getZones();
        if (configuredZones != null && !configuredZones.isEmpty()) {
            configuredZones.stream()
                    .filter(Objects::nonNull)
                    .map(String::trim)
                    .filter(zone -> !zone.isEmpty())
                    .distinct()
                    .forEach(zone -> {
                        DisksClient.ListPagedResponse response =
                                disksClient.list(gcpProperties.getProjectId(), zone);

                        List<Disk> disks = new ArrayList<>();
                        response.iterateAll().forEach(disks::add);

                        if (!disks.isEmpty()) {
                            Map<String, DiskMetrics> typeMetrics = processDisksInZone(disks, zone, collectionTime);
                            metricsMap.put(zone, typeMetrics);
                            log.debug("Processed {} disks in configured zone {}", disks.size(), zone);
                        } else {
                            log.debug("No disks found in configured zone {}", zone);
                        }
                    });

            log.info("Collected disk metrics from {} configured zones", metricsMap.size());
            return metricsMap;
        }

        DisksClient.AggregatedListPagedResponse response =
                disksClient.aggregatedList(gcpProperties.getProjectId());

        for (Map.Entry<String, com.google.cloud.compute.v1.DisksScopedList> entry : response.iterateAll()) {
            String zonePath = entry.getKey();
            com.google.cloud.compute.v1.DisksScopedList scopedList = entry.getValue();
            String zone = extractZoneName(zonePath);

            if (shouldProcessZone(zone) && scopedList.getDisksCount() > 0) {
                Map<String, DiskMetrics> typeMetrics = processDisksInZone(
                        scopedList.getDisksList(),
                        zone,
                        collectionTime
                );
                metricsMap.put(zone, typeMetrics);
            }
        }

        log.info("Collected disk metrics from {} zones", metricsMap.size());
        return metricsMap;
    }

    private Map<String, DiskMetrics> processDisksInZone(List<Disk> disks, String zone, Instant timestamp) {
        Map<String, Long> diskCounts = new HashMap<>();
        Map<String, Long> diskSizes = new HashMap<>();

        disks.forEach(disk -> {
            String diskType = extractDiskType(disk.getType());
            long sizeGb = disk.getSizeGb();

            diskCounts.merge(diskType, 1L, Long::sum);
            diskSizes.merge(diskType, sizeGb, Long::sum);
        });

        Map<String, DiskMetrics> result = new HashMap<>();
        diskCounts.forEach((type, count) -> {
            DiskMetrics metrics = DiskMetrics.builder()
                    .zone(zone)
                    .diskType(type)
                    .collectedAt(timestamp)
                    .totalDisks(count)
                    .totalSizeGb(diskSizes.getOrDefault(type, 0L))
                    .build();
            result.put(type, metrics);
        });

        return result;
    }

    private List<CloudMetrics> convertToCloudMetrics(Map<String, Map<String, DiskMetrics>> zoneTypeMetrics) {
        List<CloudMetrics> cloudMetrics = new ArrayList<>();

        zoneTypeMetrics.forEach((zone, typeMetrics) -> {
            typeMetrics.forEach((type, metrics) -> {
                Map<String, String> labels = Map.of(
                        "zone", zone,
                        "disk_type", type,
                        "project", gcpProperties.getProjectId(),
                        "cloud", "gcp"
                );

                cloudMetrics.add(CloudMetrics.builder()
                        .metricType("gcp_disk_count")
                        .value((double) metrics.getTotalDisks())
                        .labels(labels)
                        .timestamp(metrics.getCollectedAt())
                        .unit("count")
                        .build());

                cloudMetrics.add(CloudMetrics.builder()
                        .metricType("gcp_disk_usage_gb")
                        .value((double) metrics.getTotalSizeGb())
                        .labels(labels)
                        .timestamp(metrics.getCollectedAt())
                        .unit("gigabytes")
                        .build());
            });
        });

        return cloudMetrics;
    }

    private String extractDiskType(String fullTypePath) {
        if (fullTypePath == null) {
            return "unknown";
        }
        String[] parts = fullTypePath.split("/");
        return parts[parts.length - 1];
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
        return "GCP-Disk-Collector";
    }
}
