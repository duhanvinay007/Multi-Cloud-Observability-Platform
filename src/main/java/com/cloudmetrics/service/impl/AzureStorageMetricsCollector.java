package com.cloudmetrics.service.impl;

import com.azure.core.credential.TokenCredential;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.resourcemanager.AzureResourceManager;
import com.azure.resourcemanager.storage.models.StorageAccount;
import com.cloudmetrics.config.properties.AzureProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.StorageAccountMetrics;
import com.cloudmetrics.service.MetricsCollector;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class AzureStorageMetricsCollector implements MetricsCollector<StorageAccountMetrics> {

    private final AzureProperties azureProperties;

    @Override
    @Timed(value = "azure.storage.collection.time", description = "Time taken to collect Azure storage metrics")
    public List<CloudMetrics> collect() {
        if (!azureProperties.isEnabled() || !azureProperties.getStorage().isEnabled()) {
            log.debug("Azure storage metrics disabled - skipping");
            return Collections.emptyList();
        }

        log.info("Starting Azure Storage Account metrics collection for subscription: {}", 
                azureProperties.getSubscriptionId());

        try {
            StorageAccountMetrics metrics = collectStorageAccounts();
            return convertToCloudMetrics(metrics);
        } catch (Exception e) {
            log.error("Error collecting Azure storage metrics", e);
            throw new MetricsCollectionException("Failed to collect Azure storage metrics", e);
        }
    }

    private StorageAccountMetrics collectStorageAccounts() {
        Instant collectionTime = Instant.now();
        Map<String, Long> accountsByRegion = new HashMap<>();
        Map<String, Long> accountsByKind = new HashMap<>();
        Map<String, Long> accountsByReplication = new HashMap<>();
        Map<String, Long> accountsByTier = new HashMap<>();
        long totalAccounts = 0;

        try {
            TokenCredential credential = new DefaultAzureCredentialBuilder().build();
            AzureResourceManager azureResourceManager = AzureResourceManager
                    .authenticate(credential, new com.azure.core.management.profile.AzureProfile(
                            azureProperties.getTenantId(),
                            azureProperties.getSubscriptionId(),
                            com.azure.core.management.AzureEnvironment.AZURE))
                    .withSubscription(azureProperties.getSubscriptionId());

            for (StorageAccount account : azureResourceManager.storageAccounts().list()) {
                totalAccounts++;
                
                String region = account.regionName();
                accountsByRegion.merge(region, 1L, Long::sum);
                
                String kind = account.kind().toString();
                accountsByKind.merge(kind, 1L, Long::sum);
                
                String replication = account.skuType().name().toString();
                accountsByReplication.merge(replication, 1L, Long::sum);
                
                String tier = account.accessTier() != null ? account.accessTier().toString() : "Unknown";
                accountsByTier.merge(tier, 1L, Long::sum);

                log.debug("Found storage account: {} in region: {}, kind: {}, replication: {}, tier: {}", 
                        account.name(), region, kind, replication, tier);
            }

            log.info("Collected {} storage accounts across {} regions", totalAccounts, accountsByRegion.size());

        } catch (Exception e) {
            log.error("Error listing Azure storage accounts", e);
            throw e;
        }

        return StorageAccountMetrics.builder()
                .totalAccounts(totalAccounts)
                .accountsByRegion(accountsByRegion)
                .accountsByKind(accountsByKind)
                .accountsByReplication(accountsByReplication)
                .accountsByTier(accountsByTier)
                .collectedAt(collectionTime)
                .build();
    }

    private List<CloudMetrics> convertToCloudMetrics(StorageAccountMetrics metrics) {
        List<CloudMetrics> cloudMetrics = new ArrayList<>();

        // Total storage accounts metric
        cloudMetrics.add(CloudMetrics.builder()
                .metricType("azure_storage_accounts_total")
                .value((double) metrics.getTotalAccounts())
                .labels(Map.of(
                        "cloud", "azure",
                        "subscription", azureProperties.getSubscriptionId()
                ))
                .timestamp(metrics.getCollectedAt())
                .build());

        // Storage accounts by region
        metrics.getAccountsByRegion().forEach((region, count) -> {
            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("azure_storage_accounts_by_region")
                    .value(count.doubleValue())
                    .labels(Map.of(
                            "cloud", "azure",
                            "region", region,
                            "subscription", azureProperties.getSubscriptionId()
                    ))
                    .timestamp(metrics.getCollectedAt())
                    .build());
        });

        // Storage accounts by kind
        metrics.getAccountsByKind().forEach((kind, count) -> {
            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("azure_storage_accounts_by_kind")
                    .value(count.doubleValue())
                    .labels(Map.of(
                            "cloud", "azure",
                            "kind", kind,
                            "subscription", azureProperties.getSubscriptionId()
                    ))
                    .timestamp(metrics.getCollectedAt())
                    .build());
        });

        // Storage accounts by replication
        metrics.getAccountsByReplication().forEach((replication, count) -> {
            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("azure_storage_accounts_by_replication")
                    .value(count.doubleValue())
                    .labels(Map.of(
                            "cloud", "azure",
                            "replication", replication,
                            "subscription", azureProperties.getSubscriptionId()
                    ))
                    .timestamp(metrics.getCollectedAt())
                    .build());
        });

        // Storage accounts by tier
        metrics.getAccountsByTier().forEach((tier, count) -> {
            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("azure_storage_accounts_by_tier")
                    .value(count.doubleValue())
                    .labels(Map.of(
                            "cloud", "azure",
                            "tier", tier,
                            "subscription", azureProperties.getSubscriptionId()
                    ))
                    .timestamp(metrics.getCollectedAt())
                    .build());
        });

        return cloudMetrics;
    }

    @Override
    public String getCollectorName() {
        return "Azure-Storage-Collector";
    }
}
