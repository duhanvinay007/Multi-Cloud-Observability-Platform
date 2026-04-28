package com.cloudmetrics.domain.cost;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;

@Data
@Builder
public class CostResponse {
    private List<CostSummary> providers;
    private Instant generatedAt;
}
