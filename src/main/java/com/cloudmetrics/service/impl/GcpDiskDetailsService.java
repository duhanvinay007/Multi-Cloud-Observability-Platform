package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.DiskDetails;
import com.google.cloud.compute.v1.Disk;
import com.google.cloud.compute.v1.DisksClient;
import com.google.cloud.compute.v1.DisksScopedList;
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
@ConditionalOnBean(DisksClient.class)
public class GcpDiskDetailsService {

    private final DisksClient disksClient;
    private final GcpProperties gcpProperties;

    public List<DiskDetails> listDisks() {
        List<DiskDetails> disks = new ArrayList<>();
        Instant collectedAt = Instant.now();

        DisksClient.AggregatedListPagedResponse response =
                disksClient.aggregatedList(gcpProperties.getProjectId());

        for (Map.Entry<String, DisksScopedList> entry : response.iterateAll()) {
            DisksScopedList scopedList = entry.getValue();
            if (scopedList.getDisksCount() == 0) {
                continue;
            }

            String zone = extractZoneName(entry.getKey());

            for (Disk disk : scopedList.getDisksList()) {
                disks.add(toDetails(disk, zone, collectedAt));
            }
        }

        log.info("Collected detailed information for {} GCP disks", disks.size());
        return disks;
    }

    private DiskDetails toDetails(Disk disk, String zone, Instant collectedAt) {
        return DiskDetails.builder()
                .id(String.valueOf(disk.getId()))
                .name(disk.getName())
                .zone(zone)
                .type(extractDiskType(disk.getType()))
                .sizeGb(disk.getSizeGb())
                .status(disk.getStatus())
                .users(new ArrayList<>(disk.getUsersList()))
                .labels(new HashMap<>(disk.getLabelsMap()))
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

    private String extractDiskType(String fullTypePath) {
        if (fullTypePath == null || fullTypePath.isEmpty()) {
            return "unknown";
        }
        String[] parts = fullTypePath.split("/");
        return parts[parts.length - 1];
    }
}
