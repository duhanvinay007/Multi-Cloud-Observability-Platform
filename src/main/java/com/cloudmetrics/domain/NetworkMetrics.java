package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class NetworkMetrics {
    private long totalVpcs;
    private long totalSubnets;
    private long totalFirewallRules;
    private String region;
    private Instant collectedAt;
}

