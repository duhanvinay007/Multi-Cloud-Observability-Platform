package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class InstanceDetails {

    private String id;
    private String name;
    private String zone;
    private String status;
    private String machineType;
    private String machineFamily;
    private String creationTimestamp;
    private String internalIp;
    private String externalIp;
    private Map<String, String> labels;
    private List<AttachedDiskDetails> disks;
    private Instant collectedAt;

    @Data
    @Builder
    public static class AttachedDiskDetails {
        private String deviceName;
        private boolean boot;
        private boolean autoDelete;
        private String interfaceType;
        private Long sizeGb;
        private String type;
    }
}

