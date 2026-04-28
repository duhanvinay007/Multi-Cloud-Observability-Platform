package com.cloudmetrics.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StorageAccountMetrics {
    private long totalAccounts;
    private Map<String, Long> accountsByRegion;
    private Map<String, Long> accountsByKind;
    private Map<String, Long> accountsByReplication;
    private Map<String, Long> accountsByTier;
    private Instant collectedAt;
}
