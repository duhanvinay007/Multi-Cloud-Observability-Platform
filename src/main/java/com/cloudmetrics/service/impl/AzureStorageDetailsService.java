package com.cloudmetrics.service.impl;

import com.azure.core.credential.TokenCredential;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.resourcemanager.AzureResourceManager;
import com.azure.resourcemanager.storage.models.StorageAccount;
import com.cloudmetrics.config.properties.AzureProperties;
import com.cloudmetrics.domain.AzureStorageAccountDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AzureStorageDetailsService {

    private final AzureProperties azureProperties;

    public List<AzureStorageAccountDetails> getStorageAccountDetails() {
        if (!azureProperties.isEnabled() || !azureProperties.getStorage().isEnabled()) {
            log.debug("Azure storage details disabled - storage is off");
            return List.of();
        }

        log.info("Collecting detailed information for Azure storage accounts");
        List<AzureStorageAccountDetails> details = new ArrayList<>();

        try {
            TokenCredential credential = new DefaultAzureCredentialBuilder().build();
            AzureResourceManager azureResourceManager = AzureResourceManager
                    .authenticate(credential, new com.azure.core.management.profile.AzureProfile(
                            azureProperties.getTenantId(),
                            azureProperties.getSubscriptionId(),
                            com.azure.core.management.AzureEnvironment.AZURE))
                    .withSubscription(azureProperties.getSubscriptionId());

            for (StorageAccount account : azureResourceManager.storageAccounts().list()) {
                try {
                    AzureStorageAccountDetails detail = buildStorageAccountDetails(account);
                    details.add(detail);
                } catch (Exception e) {
                    log.warn("Error getting details for storage account {}: {}", 
                            account.name(), e.getMessage());
                }
            }

            log.info("Collected detailed information for {} Azure storage accounts", details.size());

        } catch (Exception e) {
            log.error("Error collecting Azure storage account details", e);
        }

        return details;
    }

    private AzureStorageAccountDetails buildStorageAccountDetails(StorageAccount account) {
        Map<String, String> endpoints = new HashMap<>();
        
        // Get all endpoints
        if (account.endPoints() != null) {
            if (account.endPoints().primary() != null) {
                if (account.endPoints().primary().blob() != null) {
                    endpoints.put("blobPrimary", account.endPoints().primary().blob());
                }
                if (account.endPoints().primary().queue() != null) {
                    endpoints.put("queuePrimary", account.endPoints().primary().queue());
                }
                if (account.endPoints().primary().table() != null) {
                    endpoints.put("tablePrimary", account.endPoints().primary().table());
                }
                if (account.endPoints().primary().file() != null) {
                    endpoints.put("filePrimary", account.endPoints().primary().file());
                }
                if (account.endPoints().primary().web() != null) {
                    endpoints.put("webPrimary", account.endPoints().primary().web());
                }
                if (account.endPoints().primary().dfs() != null) {
                    endpoints.put("dfsPrimary", account.endPoints().primary().dfs());
                }
            }
            
            // Secondary endpoints (if geo-redundant)
            if (account.endPoints().secondary() != null) {
                if (account.endPoints().secondary().blob() != null) {
                    endpoints.put("blobSecondary", account.endPoints().secondary().blob());
                }
                if (account.endPoints().secondary().queue() != null) {
                    endpoints.put("queueSecondary", account.endPoints().secondary().queue());
                }
                if (account.endPoints().secondary().table() != null) {
                    endpoints.put("tableSecondary", account.endPoints().secondary().table());
                }
                if (account.endPoints().secondary().file() != null) {
                    endpoints.put("fileSecondary", account.endPoints().secondary().file());
                }
                if (account.endPoints().secondary().web() != null) {
                    endpoints.put("webSecondary", account.endPoints().secondary().web());
                }
                if (account.endPoints().secondary().dfs() != null) {
                    endpoints.put("dfsSecondary", account.endPoints().secondary().dfs());
                }
            }
        }

        return AzureStorageAccountDetails.builder()
                .id(account.id())
                .name(account.name())
                .resourceGroup(account.resourceGroupName())
                .region(account.regionName())
                .kind(account.kind().toString())
                .skuName(account.skuType().name().toString())
                .tier(account.accessTier() != null ? account.accessTier().toString() : "Unknown")
                .provisioningState(account.provisioningState() != null ? 
                        account.provisioningState().toString() : "Unknown")
                .primaryLocation(account.regionName())
                .secondaryLocation(null)
                .statusOfPrimary(account.provisioningState() != null ? 
                        account.provisioningState().toString() : "Unknown")
                .statusOfSecondary("Unknown")
                .endpoints(endpoints)
                .httpsOnly(account.isAccessAllowedFromAllNetworks())
                .isHnsEnabled(account.isHnsEnabled())
                .allowBlobPublicAccess(false)
                .minimumTlsVersion(account.minimumTlsVersion() != null ? 
                        account.minimumTlsVersion().toString() : "TLS1_0")
                .tags(account.tags())
                .build();
    }
}
