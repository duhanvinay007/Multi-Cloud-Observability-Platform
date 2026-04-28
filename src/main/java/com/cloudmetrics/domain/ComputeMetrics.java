package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class ComputeMetrics {
    private long totalInstances;
    private long runningInstances;
    private long stoppedInstances;
    private String zone;
    private Instant collectedAt;
}
