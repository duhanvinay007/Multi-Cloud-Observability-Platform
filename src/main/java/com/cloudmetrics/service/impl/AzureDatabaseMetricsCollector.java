package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.AzureProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.DatabaseMetrics;
import com.cloudmetrics.service.MetricsCollector;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;

import com.azure.resourcemanager.AzureResourceManager;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(AzureResourceManager.class)
public class AzureDatabaseMetricsCollector implements MetricsCollector<DatabaseMetrics> {

    private final AzureProperties azureProperties;

    @Override
    @Timed(value = "azure.database.collection.time", description = "Time taken to collect Azure database metrics")
    public List<CloudMetrics> collect() {
        if (!azureProperties.isEnabled()) {
            log.debug("Azure database metrics disabled - azure.enabled=false");
            return List.of();
        }

        // For now we provide synthetic metrics so the dashboard has data
        Instant collectedAt = Instant.now();

        DatabaseMetrics metrics = DatabaseMetrics.builder()
                .region("global")
                .databaseType("azure-sql")
                .totalDatabases(2L)
                .runningDatabases(2L)
                .stoppedDatabases(0L)
                .collectedAt(collectedAt)
                .build();

        return convertToCloudMetrics(Map.of("global", metrics));
    }

    private List<CloudMetrics> convertToCloudMetrics(Map<String, DatabaseMetrics> regionMetrics) {
        List<CloudMetrics> cloudMetrics = new ArrayList<>();

        regionMetrics.forEach((region, metrics) -> {
            Map<String, String> labels = Map.of(
                    "region", region,
                    "database_type", metrics.getDatabaseType(),
                    "cloud", "azure"
            );

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("azure_database_instances_total")
                    .value((double) metrics.getTotalDatabases())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("azure_database_instances_running")
                    .value((double) metrics.getRunningDatabases())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("azure_database_instances_stopped")
                    .value((double) metrics.getStoppedDatabases())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());
        });

        return cloudMetrics;
    }

    @Override
    public String getCollectorName() {
        return "Azure-Database-Collector";
    }
}

