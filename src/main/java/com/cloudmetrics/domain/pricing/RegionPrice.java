package com.cloudmetrics.domain.pricing;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegionPrice {
    private String cloud;
    private String region;
    private String name;
    private double computePerHour;
    private double storagePerGbMonth;
    private double egressPerGb;
    private String currency;
}
