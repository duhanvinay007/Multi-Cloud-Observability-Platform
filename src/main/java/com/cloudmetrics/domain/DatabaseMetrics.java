package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class DatabaseMetrics {
    private long totalDatabases;
    private long runningDatabases;
    private long stoppedDatabases;
    private String region;
    private String databaseType;
    private Instant collectedAt;
}

