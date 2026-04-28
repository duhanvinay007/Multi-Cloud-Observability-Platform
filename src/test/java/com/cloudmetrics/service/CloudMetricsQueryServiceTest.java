package com.cloudmetrics.service;

import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.CloudProvider;
import com.cloudmetrics.domain.MetricServiceType;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CloudMetricsQueryServiceTest {

    @Test
    void collectByProviderReturnsOnlyThatProvidersMetrics() {
        CloudMetricsQueryService service = new CloudMetricsQueryService(List.of(
                collector("GCP-Compute-Collector", metric("gcp_cpu")),
                collector("Azure-Compute-Collector", metric("azure_cpu"))
        ));

        List<CloudMetrics> metrics = service.collectByProvider(CloudProvider.GCP);

        assertThat(metrics)
                .extracting(CloudMetrics::getMetricType)
                .containsExactly("gcp_cpu");
    }

    @Test
    void collectByProviderAndServiceUsesReusableCollectorMetadata() {
        CloudMetricsQueryService service = new CloudMetricsQueryService(List.of(
                collector("GCP-StorageBucket-Collector", metric("gcp_bucket")),
                collector("GCP-Disk-Collector", metric("gcp_disk")),
                collector("Azure-Storage-Collector", metric("azure_storage"))
        ));

        List<CloudMetrics> metrics = service.collectByProviderAndService(
                CloudProvider.GCP,
                MetricServiceType.STORAGE_BUCKET
        );

        assertThat(metrics)
                .extracting(CloudMetrics::getMetricType)
                .containsExactly("gcp_bucket");
    }

    @Test
    void collectAllKeepsGoingWhenOneProviderFails() {
        CloudMetricsQueryService service = new CloudMetricsQueryService(List.of(
                failingCollector("GCP-Compute-Collector"),
                collector("Azure-Compute-Collector", metric("azure_cpu"))
        ));

        List<CloudMetrics> metrics = service.collectAll();

        assertThat(metrics)
                .extracting(CloudMetrics::getMetricType)
                .containsExactly("azure_cpu");
    }

    private MetricsCollector<Object> collector(String collectorName, CloudMetrics metric) {
        return new MetricsCollector<>() {
            @Override
            public List<CloudMetrics> collect() {
                return List.of(metric);
            }

            @Override
            public String getCollectorName() {
                return collectorName;
            }
        };
    }

    private MetricsCollector<Object> failingCollector(String collectorName) {
        return new MetricsCollector<>() {
            @Override
            public List<CloudMetrics> collect() {
                throw new IllegalStateException("collector unavailable");
            }

            @Override
            public String getCollectorName() {
                return collectorName;
            }
        };
    }

    private CloudMetrics metric(String type) {
        return CloudMetrics.builder()
                .metricType(type)
                .value(1.0)
                .labels(Map.of("source", "unit-test"))
                .timestamp(Instant.now())
                .unit("count")
                .build();
    }
}
