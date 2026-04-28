package com.cloudmetrics.service;

import com.cloudmetrics.domain.CloudProvider;
import com.cloudmetrics.domain.cost.CostResponse;
import com.cloudmetrics.domain.cost.CostSummary;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CostQueryServiceTest {

    @Test
    void getSummaryAggregatesConfiguredProviders() {
        CostQueryService service = new CostQueryService(List.of(
                costService("gcp", 25.0),
                costService("azure", 40.0)
        ));

        CostResponse response = service.getSummary();

        assertThat(response.getProviders())
                .extracting(CostSummary::getCloud)
                .containsExactly("gcp", "azure");
        assertThat(response.getGeneratedAt()).isNotNull();
    }

    @Test
    void getProviderCostReturnsServiceUnavailableForMissingProvider() {
        CostQueryService service = new CostQueryService(List.of(costService("gcp", 25.0)));

        ResponseEntity<CostSummary> response = service.getProviderCost(CloudProvider.AZURE);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getCloud()).isEqualTo("azure");
    }

    private CostService costService(String cloud, double amount) {
        return new CostService() {
            @Override
            public String getCloud() {
                return cloud;
            }

            @Override
            public CostSummary getCostSummary() {
                return CostSummary.builder()
                        .cloud(cloud)
                        .totalAmount(amount)
                        .currency("USD")
                        .status("OK")
                        .build();
            }
        };
    }
}
