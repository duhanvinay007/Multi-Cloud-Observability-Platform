package com.cloudmetrics.domain;

import java.util.Arrays;

public enum MetricServiceType {
    COMPUTE("compute", "Compute"),
    STORAGE("storage", "Storage"),
    STORAGE_BUCKET("storage-bucket", "StorageBucket"),
    NETWORK("network", "Network"),
    LOAD_BALANCER("loadbalancer", "LoadBalancer"),
    DATABASE("database", "Database"),
    DISK("disk", "Disk"),
    COST("cost", "Cost");

    private final String id;
    private final String collectorToken;

    MetricServiceType(String id, String collectorToken) {
        this.id = id;
        this.collectorToken = collectorToken;
    }

    public String getId() {
        return id;
    }

    public String getCollectorToken() {
        return collectorToken;
    }

    public static MetricServiceType fromId(String id) {
        return Arrays.stream(values())
                .filter(type -> type.id.equalsIgnoreCase(id)
                        || type.name().equalsIgnoreCase(id)
                        || type.collectorToken.equalsIgnoreCase(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported metric service: " + id));
    }
}
