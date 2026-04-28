package com.cloudmetrics.service;

import com.cloudmetrics.domain.cost.CostSummary;

public interface CostService {
    String getCloud();
    CostSummary getCostSummary();
}
