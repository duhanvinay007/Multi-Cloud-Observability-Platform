package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class LoadBalancerMetrics {
    private long totalLoadBalancers;
    private long activeLoadBalancers;
    private String region;
    private String loadBalancerType;
    private Instant collectedAt;
}

