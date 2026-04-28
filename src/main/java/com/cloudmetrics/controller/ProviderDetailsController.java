package com.cloudmetrics.controller;

import com.cloudmetrics.domain.AzureDiskDetails;
import com.cloudmetrics.domain.AzureInstanceDetails;
import com.cloudmetrics.domain.AzureStorageAccountDetails;
import com.cloudmetrics.domain.DatabaseInstanceDetails;
import com.cloudmetrics.domain.DiskDetails;
import com.cloudmetrics.domain.InstanceDetails;
import com.cloudmetrics.domain.NetworkDetails;
import com.cloudmetrics.service.impl.AzureDatabaseDetailsService;
import com.cloudmetrics.service.impl.AzureDiskDetailsService;
import com.cloudmetrics.service.impl.AzureInstanceDetailsService;
import com.cloudmetrics.service.impl.AzureStorageDetailsService;
import com.cloudmetrics.service.impl.GcpDatabaseDetailsService;
import com.cloudmetrics.service.impl.GcpDiskDetailsService;
import com.cloudmetrics.service.impl.GcpInstanceDetailsService;
import com.cloudmetrics.service.impl.GcpNetworkDetailsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/metrics")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class ProviderDetailsController {

    private static final String GCP_ERROR = "GCP credentials not configured or permission denied";
    private static final String AZURE_DISABLED = "Azure metrics are disabled or not configured";
    private static final String AZURE_ERROR = "Azure credentials not configured or permission denied";

    private final ObjectProvider<GcpInstanceDetailsService> gcpInstanceDetailsService;
    private final ObjectProvider<GcpDiskDetailsService> gcpDiskDetailsService;
    private final ObjectProvider<GcpNetworkDetailsService> gcpNetworkDetailsService;
    private final ObjectProvider<GcpDatabaseDetailsService> gcpDatabaseDetailsService;
    private final ObjectProvider<AzureInstanceDetailsService> azureInstanceDetailsService;
    private final ObjectProvider<AzureDiskDetailsService> azureDiskDetailsService;
    private final ObjectProvider<AzureDatabaseDetailsService> azureDatabaseDetailsService;
    private final ObjectProvider<AzureStorageDetailsService> azureStorageDetailsService;

    @GetMapping("/gcp/compute/instances")
    public ResponseEntity<Map<String, Object>> getGcpComputeInstances() {
        GcpInstanceDetailsService service = gcpInstanceDetailsService.getIfAvailable();
        if (service == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseFactory.unavailable(GCP_ERROR));
        }

        try {
            List<InstanceDetails> instances = service.listInstances();
            return ResponseEntity.ok(ApiResponseFactory.list("instances", instances));
        } catch (Exception e) {
            log.error("Error getting GCP instance details", e);
            return ResponseEntity.ok(ApiResponseFactory.listError("instances", GCP_ERROR));
        }
    }

    @GetMapping("/gcp/storage/disks")
    public ResponseEntity<Map<String, Object>> getGcpDiskDetails() {
        GcpDiskDetailsService service = gcpDiskDetailsService.getIfAvailable();
        if (service == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseFactory.unavailable(GCP_ERROR));
        }

        try {
            List<DiskDetails> disks = service.listDisks();
            return ResponseEntity.ok(ApiResponseFactory.list("disks", disks));
        } catch (Exception e) {
            log.error("Error getting GCP disk details", e);
            return ResponseEntity.ok(ApiResponseFactory.listError("disks", GCP_ERROR));
        }
    }

    @GetMapping("/gcp/network/details")
    public ResponseEntity<Map<String, Object>> getGcpNetworkDetails() {
        GcpNetworkDetailsService service = gcpNetworkDetailsService.getIfAvailable();
        if (service == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseFactory.unavailable(GCP_ERROR));
        }

        try {
            List<NetworkDetails> networks = service.listNetworks();
            return ResponseEntity.ok(ApiResponseFactory.list("networks", networks));
        } catch (Exception e) {
            log.error("Error getting GCP network details", e);
            return ResponseEntity.ok(ApiResponseFactory.listError("networks", GCP_ERROR));
        }
    }

    @GetMapping("/gcp/databases/details")
    public ResponseEntity<Map<String, Object>> getGcpDatabaseDetails() {
        GcpDatabaseDetailsService service = gcpDatabaseDetailsService.getIfAvailable();
        if (service == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseFactory.unavailable(GCP_ERROR));
        }

        try {
            List<DatabaseInstanceDetails> instances = service.listInstances();
            return ResponseEntity.ok(ApiResponseFactory.list("instances", instances));
        } catch (Exception e) {
            log.error("Error getting GCP database details", e);
            return ResponseEntity.ok(ApiResponseFactory.listError("instances", GCP_ERROR));
        }
    }

    @GetMapping("/azure/compute/instances")
    public ResponseEntity<Map<String, Object>> getAzureInstanceDetails() {
        AzureInstanceDetailsService service = azureInstanceDetailsService.getIfAvailable();
        if (service == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseFactory.unavailable(AZURE_DISABLED));
        }

        try {
            List<AzureInstanceDetails> instances = service.listInstances();
            return ResponseEntity.ok(ApiResponseFactory.list("instances", instances));
        } catch (Exception e) {
            log.error("Error getting Azure instance details", e);
            return ResponseEntity.ok(ApiResponseFactory.listError("instances", AZURE_ERROR));
        }
    }

    @GetMapping("/azure/storage/disks")
    public ResponseEntity<Map<String, Object>> getAzureDiskDetails() {
        AzureDiskDetailsService service = azureDiskDetailsService.getIfAvailable();
        if (service == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseFactory.unavailable(AZURE_DISABLED));
        }

        try {
            List<AzureDiskDetails> disks = service.listDisks();
            return ResponseEntity.ok(ApiResponseFactory.list("disks", disks));
        } catch (Exception e) {
            log.error("Error getting Azure disk details", e);
            return ResponseEntity.ok(ApiResponseFactory.listError("disks", AZURE_ERROR));
        }
    }

    @GetMapping("/azure/databases/details")
    public ResponseEntity<Map<String, Object>> getAzureDatabaseDetails() {
        AzureDatabaseDetailsService service = azureDatabaseDetailsService.getIfAvailable();
        if (service == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseFactory.unavailable(AZURE_DISABLED));
        }

        try {
            List<DatabaseInstanceDetails> instances = service.listInstances();
            return ResponseEntity.ok(ApiResponseFactory.list("instances", instances));
        } catch (Exception e) {
            log.error("Error getting Azure database details", e);
            return ResponseEntity.ok(ApiResponseFactory.listError("instances", AZURE_ERROR));
        }
    }

    @GetMapping("/azure/storage/accounts")
    public ResponseEntity<Map<String, Object>> getAzureStorageAccounts() {
        AzureStorageDetailsService service = azureStorageDetailsService.getIfAvailable();
        if (service == null) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponseFactory.unavailable(AZURE_DISABLED));
        }

        try {
            List<AzureStorageAccountDetails> accounts = service.getStorageAccountDetails();
            return ResponseEntity.ok(ApiResponseFactory.list("accounts", accounts));
        } catch (Exception e) {
            log.error("Error getting Azure storage account details", e);
            return ResponseEntity.ok(ApiResponseFactory.listError("accounts", AZURE_ERROR + ": " + e.getMessage()));
        }
    }
}
