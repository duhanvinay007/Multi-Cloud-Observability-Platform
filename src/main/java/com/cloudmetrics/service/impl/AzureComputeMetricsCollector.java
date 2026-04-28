package com.cloudmetrics.service.impl;

import com.azure.resourcemanager.AzureResourceManager;
import com.azure.resourcemanager.compute.models.PowerState;
import com.azure.resourcemanager.compute.models.VirtualMachine;
import com.cloudmetrics.config.properties.AzureProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.ComputeMetrics;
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
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(AzureResourceManager.class)
public class AzureComputeMetricsCollector implements MetricsCollector<ComputeMetrics> {

    private final AzureResourceManager azureResourceManager;
    private final AzureProperties azureProperties;

    @Override
    @Timed(value = "azure.compute.collection.time", description = "Time taken to collect Azure compute metrics")
    public List<CloudMetrics> collect() {
        if (!azureProperties.isEnabled() || !azureProperties.getCompute().isEnabled()) {
            log.debug("Azure compute metrics disabled - skipping");
            return Collections.emptyList();
        }

        try {
            Map<String, ComputeMetrics> metricsByRegion = collectInstancesByRegion();
            return convertToCloudMetrics(metricsByRegion);
        } catch (Exception ex) {
            log.error("Error collecting Azure compute metrics", ex);
            throw new MetricsCollectionException("Failed to collect Azure compute metrics", ex);
        }
    }

    private Map<String, ComputeMetrics> collectInstancesByRegion() {
        Map<String, List<VirtualMachine>> vmsByRegion = new HashMap<>();

        azureResourceManager.virtualMachines().list().forEach(vm -> {
            String region = vm.regionName();
            if (shouldSkipRegion(region)) {
                return;
            }
            vmsByRegion.computeIfAbsent(region, key -> new ArrayList<>()).add(vm);
        });

        Instant collectionTime = Instant.now();
        Map<String, ComputeMetrics> metricsMap = new HashMap<>();

        vmsByRegion.forEach((region, vms) -> {
            ComputeMetrics metrics = processInstances(vms, region, collectionTime);
            metricsMap.put(region, metrics);
            log.debug("Processed {} Azure VMs in region {}", vms.size(), region);
        });

        log.info("Collected Azure compute metrics from {} regions", metricsMap.size());
        return metricsMap;
    }


    private ComputeMetrics processInstances(List<VirtualMachine> vms, String region, Instant timestamp) {
        AtomicLong total = new AtomicLong();
        AtomicLong running = new AtomicLong();
        AtomicLong stopped = new AtomicLong();

        vms.forEach(vm -> {
            total.incrementAndGet();
            PowerState state = vm.powerState();
            if (state != null && PowerState.RUNNING.equals(state)) {
                running.incrementAndGet();
            } else {
                stopped.incrementAndGet();
            }
        });

        return ComputeMetrics.builder()
                .zone(region)
                .totalInstances(total.get())
                .runningInstances(running.get())
                .stoppedInstances(stopped.get())
                .collectedAt(timestamp)
                .build();
    }

    private List<CloudMetrics> convertToCloudMetrics(Map<String, ComputeMetrics> regionMetrics) {
        List<CloudMetrics> metrics = new ArrayList<>();

        regionMetrics.forEach((region, computeMetrics) -> {
            Map<String, String> labels = Map.of(
                    "region", region,
                    "cloud", "azure"
            );

            metrics.add(CloudMetrics.builder()
                    .metricType("azure_compute_instances_total")
                    .value((double) computeMetrics.getTotalInstances())
                    .labels(labels)
                    .timestamp(computeMetrics.getCollectedAt())
                    .unit("count")
                    .build());

            metrics.add(CloudMetrics.builder()
                    .metricType("azure_compute_instances_running")
                    .value((double) computeMetrics.getRunningInstances())
                    .labels(labels)
                    .timestamp(computeMetrics.getCollectedAt())
                    .unit("count")
                    .build());

            metrics.add(CloudMetrics.builder()
                    .metricType("azure_compute_instances_stopped")
                    .value((double) computeMetrics.getStoppedInstances())
                    .labels(labels)
                    .timestamp(computeMetrics.getCollectedAt())
                    .unit("count")
                    .build());
        });

        return metrics;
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
        return "Azure-Compute-Collector";
    }
}
