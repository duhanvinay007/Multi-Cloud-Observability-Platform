package com.cloudmetrics.config.properties;

import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Data
@Validated
@ConfigurationProperties(prefix = "metrics")
public class MetricsProperties {

    @Positive
    private long collectionIntervalMs = 300000; // 5 minutes

    @Positive
    private int retryAttempts = 3;

    @Positive
    private long retryDelayMs = 5000;

    private boolean enableDetailedMetrics = true;
}
