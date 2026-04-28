package com.cloudmetrics.service.impl;

import com.azure.resourcemanager.AzureResourceManager;
import com.azure.resourcemanager.compute.models.Disk;
import com.azure.resourcemanager.compute.models.DiskSkuTypes;
import com.cloudmetrics.config.properties.AzureProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.DiskMetrics;
import com.cloudmetrics.service.MetricsCollector;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(AzureResourceManager.class)
public class AzureDiskMetricsCollector implements MetricsCollector<DiskMetrics> {

    private final AzureResourceManager azureResourceManager;
    private final AzureProperties azureProperties;

    @Override
    @Timed(value = "azure.disk.collection.time", description = "Time taken to collect Azure disk metrics")
    public List<CloudMetrics> collect() {
        if (!azureProperties.isEnabled() || !azureProperties.getStorage().isEnabled()) {
            log.debug("Azure storage metrics disabled - skipping");
            return Collections.emptyList();
        }

        try {
            Map<String, Map<String, DiskMetrics>> metrics = collectDisksByRegionAndType();
            return convertToCloudMetrics(metrics);
        } catch (Exception ex) {
            log.error("Error collecting Azure disk metrics", ex);
            throw new MetricsCollectionException("Failed to collect Azure disk metrics", ex);
        }
    }

    private Map<String, Map<String, DiskMetrics>> collectDisksByRegionAndType() {
        Map<String, Map<String, DiskMetrics>> regionTypeMetrics = new HashMap<>();
        Instant collectedAt = Instant.now();

        azureResourceManager.disks().list().forEach(disk -> {
            String region = disk.regionName();
            if (shouldSkipRegion(region)) {
                return;
            }

            String diskType = disk.sku() != null ? disk.sku().toString() : DiskSkuTypes.STANDARD_LRS.toString();
            long sizeGb = disk.sizeInGB();

            Map<String, DiskMetrics> typeMetrics = regionTypeMetrics.computeIfAbsent(region, key -> new HashMap<>());
            DiskMetrics metrics = typeMetrics.computeIfAbsent(diskType, key -> DiskMetrics.builder()
                    .diskType(diskType)
                    .zone(region)
                    .collectedAt(collectedAt)
                    .totalDisks(0L)
                    .totalSizeGb(0L)
                    .build());

            metrics.setTotalDisks(metrics.getTotalDisks() + 1);
            metrics.setTotalSizeGb(metrics.getTotalSizeGb() + sizeGb);
        });

        log.info("Collected Azure disk metrics from {} regions", regionTypeMetrics.size());
        return regionTypeMetrics;
    }

    private List<CloudMetrics> convertToCloudMetrics(Map<String, Map<String, DiskMetrics>> metrics) {
        List<CloudMetrics> cloudMetrics = new ArrayList<>();

        metrics.forEach((region, typeMetrics) -> typeMetrics.forEach((type, diskMetrics) -> {
            Map<String, String> labels = Map.of(
                    "region", region,
                    "disk_type", type,
                    "cloud", "azure"
            );

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("azure_disk_count")
                    .value((double) diskMetrics.getTotalDisks())
                    .labels(labels)
                    .timestamp(diskMetrics.getCollectedAt())
                    .unit("count")
                    .build());

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("azure_disk_usage_gb")
                    .value((double) diskMetrics.getTotalSizeGb())
                    .labels(labels)
                    .timestamp(diskMetrics.getCollectedAt())
                    .unit("gigabytes")
                    .build());
        }));

        return cloudMetrics;
    }

    private boolean shouldSkipRegion(String region) {
        List<String> configuredRegions = azureProperties.getRegions();
        if (CollectionUtils.isEmpty(configuredRegions)) {
            return false;
        }
        return region == null || configuredRegions.stream().noneMatch(r -> r.equalsIgnoreCase(region));
    }

    @Override
    public String getCollectorName() {
        return "Azure-Disk-Collector";
    }
}
