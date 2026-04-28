package com.cloudmetrics.domain;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
public class CloudMetrics {
    private String metricType;
    private Double value;
    private Map<String, String> labels;
    private Instant timestamp;
    private String unit;
}