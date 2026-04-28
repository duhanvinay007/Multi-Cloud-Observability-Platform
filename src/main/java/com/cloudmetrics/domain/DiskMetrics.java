package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class DiskMetrics {
    private long totalDisks;
    private long totalSizeGb;
    private String diskType;
    private String zone;
    private Instant collectedAt;
}