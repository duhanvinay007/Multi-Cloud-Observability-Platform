package com.cloudmetrics.domain;

import java.util.Arrays;

public enum CloudProvider {
    AWS("aws", "AWS"),
    GCP("gcp", "GCP"),
    AZURE("azure", "Azure");

    private final String id;
    private final String displayName;

    CloudProvider(String id, String displayName) {
        this.id = id;
        this.displayName = displayName;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public static CloudProvider fromId(String id) {
        return Arrays.stream(values())
                .filter(provider -> provider.id.equalsIgnoreCase(id)
                        || provider.name().equalsIgnoreCase(id)
                        || provider.displayName.equalsIgnoreCase(id))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported cloud provider: " + id));
    }
}
