package com.cloudmetrics.domain.cost;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CostBreakdownItem {
    private String name;
    private double amount;
    private String currency;
}
