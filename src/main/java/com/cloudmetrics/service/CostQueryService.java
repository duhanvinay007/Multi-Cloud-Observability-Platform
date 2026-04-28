package com.cloudmetrics.service;

import com.cloudmetrics.domain.CloudProvider;
import com.cloudmetrics.domain.cost.CostResponse;
import com.cloudmetrics.domain.cost.CostSummary;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CostQueryService {

    private final List<CostService> costServices;

    public CostResponse getSummary() {
        if (costServices == null || costServices.isEmpty()) {
            return CostResponse.builder()
                    .providers(Collections.emptyList())
                    .generatedAt(Instant.now())
                    .build();
        }

        return CostResponse.builder()
                .providers(costServices.stream()
                        .map(CostService::getCostSummary)
                        .toList())
                .generatedAt(Instant.now())
                .build();
    }

    public ResponseEntity<CostSummary> getProviderCost(CloudProvider provider) {
        if (costServices == null || costServices.isEmpty()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(unavailable(provider, "Cost services not configured"));
        }

        return costServices.stream()
                .filter(service -> service.getCloud().equalsIgnoreCase(provider.getId()))
                .findFirst()
                .map(costService -> ResponseEntity.ok(costService.getCostSummary()))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(unavailable(provider, "Cost service not available for " + provider.getId())));
    }

    private CostSummary unavailable(CloudProvider provider, String status) {
        return CostSummary.builder()
                .cloud(provider.getId())
                .status(status)
                .build();
    }
}
