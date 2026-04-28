package com.cloudmetrics.service.impl;

import com.azure.resourcemanager.AzureResourceManager;
import com.azure.resourcemanager.compute.models.Disk;
import com.cloudmetrics.config.properties.AzureProperties;
import com.cloudmetrics.domain.AzureDiskDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(AzureResourceManager.class)
public class AzureDiskDetailsService {

    private final AzureResourceManager azureResourceManager;
    private final AzureProperties azureProperties;

    public List<AzureDiskDetails> listDisks() {
        if (!azureProperties.isEnabled() || !azureProperties.getStorage().isEnabled()) {
            log.debug("Azure disk details disabled - storage is off");
            return List.of();
        }

        List<AzureDiskDetails> result = new ArrayList<>();
        Instant collectedAt = Instant.now();

        azureResourceManager.disks().list().forEach(disk -> {
            String region = disk.regionName();
            if (shouldSkipRegion(region)) {
                return;
            }

            result.add(AzureDiskDetails.builder()
                    .id(disk.id())
                    .name(disk.name())
                    .region(region)
                    .resourceGroup(disk.resourceGroupName())
                    .type(disk.sku() != null ? disk.sku().toString() : "unknown")
                    .sizeGb((long) disk.sizeInGB())
                    .tags(new HashMap<>(disk.tags()))
                    .collectedAt(collectedAt)
                    .build());
        });

        log.info("Collected detailed information for {} Azure disks", result.size());
        return result;
    }

    private boolean shouldSkipRegion(String region) {
        var configuredRegions = azureProperties.getRegions();
        if (CollectionUtils.isEmpty(configuredRegions)) {
            return false;
        }
        return region == null || configuredRegions.stream().noneMatch(r -> r.equalsIgnoreCase(region));
    }
}
