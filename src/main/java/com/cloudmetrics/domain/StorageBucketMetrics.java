package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class StorageBucketMetrics {
    private long totalBuckets;
    private long totalSizeBytes;
    private String region;
    private String storageClass;
    private Instant collectedAt;
}

