package com.cloudmetrics.domain.cost;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
@Builder
public class CostSummary {
    private String cloud;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private double totalAmount;
    private double forecastAmount;
    private double dailyAverage;
    private String currency;
    private List<CostTimeSeriesPoint> dailyCosts;
    private List<CostBreakdownItem> topServices;
    private List<CostBreakdownItem> topProjects;
    private String status;
}
