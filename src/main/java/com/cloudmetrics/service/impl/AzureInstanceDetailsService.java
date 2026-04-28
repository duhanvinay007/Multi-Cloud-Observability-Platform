package com.cloudmetrics.service.impl;

import com.azure.resourcemanager.AzureResourceManager;
import com.azure.resourcemanager.compute.models.PowerState;
import com.azure.resourcemanager.compute.models.VirtualMachine;
import com.cloudmetrics.config.properties.AzureProperties;
import com.cloudmetrics.domain.AzureInstanceDetails;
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
public class AzureInstanceDetailsService {

    private final AzureResourceManager azureResourceManager;
    private final AzureProperties azureProperties;

    public List<AzureInstanceDetails> listInstances() {
        if (!azureProperties.isEnabled() || !azureProperties.getCompute().isEnabled()) {
            log.debug("Azure compute details disabled - configuration says compute is off");
            return List.of();
        }

        List<AzureInstanceDetails> result = new ArrayList<>();
        Instant collectedAt = Instant.now();

        azureResourceManager.virtualMachines().list().forEach(vm -> {
            String region = vm.regionName();
            if (shouldSkipRegion(region)) {
                return;
            }

            String privateIp = null;
            String publicIp = null;
            try {
                if (vm.getPrimaryNetworkInterface() != null) {
                    privateIp = vm.getPrimaryNetworkInterface().primaryPrivateIP();
                    if (vm.getPrimaryPublicIPAddress() != null) {
                        publicIp = vm.getPrimaryPublicIPAddress().ipAddress();
                    }
                }
            } catch (Exception e) {
                log.debug("Error resolving IPs for VM {}", vm.name(), e);
            }

            List<String> diskIds = new ArrayList<>();
            vm.dataDisks().values().forEach(d -> {
                if (d.id() != null) {
                    diskIds.add(d.id());
                }
            });
            if (vm.osDiskId() != null) {
                diskIds.add(vm.osDiskId());
            }

            PowerState powerState = vm.powerState();
            String powerStateValue = powerState != null ? powerState.toString() : "UNKNOWN";

            result.add(AzureInstanceDetails.builder()
                    .id(vm.id())
                    .name(vm.name())
                    .region(region)
                    .resourceGroup(vm.resourceGroupName())
                    .size(vm.size() != null ? vm.size().toString() : "unknown")
                    .powerState(powerStateValue)
                    .privateIp(privateIp)
                    .publicIp(publicIp)
                    .tags(new HashMap<>(vm.tags()))
                    .diskIds(diskIds)
                    .collectedAt(collectedAt)
                    .build());
        });

        log.info("Collected detailed information for {} Azure VMs", result.size());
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

