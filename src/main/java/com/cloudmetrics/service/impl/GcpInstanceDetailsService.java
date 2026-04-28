package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.InstanceDetails;
import com.google.cloud.compute.v1.AttachedDisk;
import com.google.cloud.compute.v1.Instance;
import com.google.cloud.compute.v1.InstancesClient;
import com.google.cloud.compute.v1.InstancesScopedList;
import com.google.cloud.compute.v1.NetworkInterface;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(InstancesClient.class)
public class GcpInstanceDetailsService {

    private final InstancesClient instancesClient;
    private final GcpProperties gcpProperties;

    public List<InstanceDetails> listInstances() {
        List<InstanceDetails> instances = new ArrayList<>();
        Instant collectedAt = Instant.now();

        InstancesClient.AggregatedListPagedResponse response =
                instancesClient.aggregatedList(gcpProperties.getProjectId());

        for (Map.Entry<String, InstancesScopedList> entry : response.iterateAll()) {
            InstancesScopedList scopedList = entry.getValue();
            if (scopedList.getInstancesCount() == 0) {
                continue;
            }

            String zone = extractZoneName(entry.getKey());

            for (Instance instance : scopedList.getInstancesList()) {
                instances.add(toDetails(instance, zone, collectedAt));
            }
        }

        log.info("Collected detailed information for {} GCP instances", instances.size());
        return instances;
    }

    private InstanceDetails toDetails(Instance instance, String zone, Instant collectedAt) {
        String internalIp = null;
        String externalIp = null;

        if (!instance.getNetworkInterfacesList().isEmpty()) {
            NetworkInterface nic = instance.getNetworkInterfaces(0);
            internalIp = nic.getNetworkIP();

            if (!nic.getAccessConfigsList().isEmpty()) {
                externalIp = nic.getAccessConfigs(0).getNatIP();
            }
        }

        List<InstanceDetails.AttachedDiskDetails> disks = new ArrayList<>();
        for (AttachedDisk disk : instance.getDisksList()) {
            InstanceDetails.AttachedDiskDetails diskDetails =
                    InstanceDetails.AttachedDiskDetails.builder()
                            .deviceName(disk.getDeviceName())
                            .boot(disk.getBoot())
                            .autoDelete(disk.getAutoDelete())
                            .interfaceType(disk.getInterface())
                            .sizeGb(disk.hasDiskSizeGb() ? disk.getDiskSizeGb() : null)
                            .type(disk.getType())
                            .build();
            disks.add(diskDetails);
        }

        Map<String, String> labels = new HashMap<>(instance.getLabelsMap());

        return InstanceDetails.builder()
                .id(String.valueOf(instance.getId()))
                .name(instance.getName())
                .zone(zone)
                .status(instance.getStatus())
                .machineType(extractMachineType(instance.getMachineType()))
                .machineFamily(extractMachineFamily(instance.getMachineType()))
                .creationTimestamp(instance.getCreationTimestamp())
                .internalIp(internalIp)
                .externalIp(externalIp)
                .labels(labels)
                .disks(disks)
                .collectedAt(collectedAt)
                .build();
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

    private String extractMachineType(String fullMachineType) {
        if (fullMachineType == null || fullMachineType.isEmpty()) {
            return "unknown";
        }
        if (fullMachineType.contains("/machineTypes/")) {
            String[] parts = fullMachineType.split("/");
            return parts[parts.length - 1];
        }
        return fullMachineType;
    }

    private String extractMachineFamily(String fullMachineType) {
        String machineType = extractMachineType(fullMachineType);
        if (machineType.contains("-")) {
            return machineType.split("-")[0];
        }
        return machineType;
    }
}

