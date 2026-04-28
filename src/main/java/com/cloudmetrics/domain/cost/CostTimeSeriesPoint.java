package com.cloudmetrics.domain.cost;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
public class CostTimeSeriesPoint {
    private LocalDate date;
    private double amount;
    private String currency;
}
