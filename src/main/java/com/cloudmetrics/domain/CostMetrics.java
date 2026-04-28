package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;

@Data
@Builder
public class CostMetrics {
    private double totalCost;
    private String currency;
    private String period; // daily, monthly
    private String service;
    private Instant collectedAt;
}

