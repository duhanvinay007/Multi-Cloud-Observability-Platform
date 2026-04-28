package com.cloudmetrics.service;

import com.cloudmetrics.domain.pricing.RegionPrice;
import com.cloudmetrics.domain.pricing.RegionPricingResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Azure Retail Prices API Service
 * Uses the public Azure Retail Prices API (no authentication required)
 * https://learn.microsoft.com/en-us/rest/api/cost-management/retail-prices/azure-retail-prices
 */
@Slf4j
@Service
public class AzureRetailPricingService {

    private static final String AZURE_RETAIL_PRICES_API = "https://prices.azure.com/api/retail/prices";
    
    // Target regions for pricing comparison
    private static final List<String> TARGET_REGIONS = List.of(
            "eastus", "westus2", "westeurope", "northeurope", 
            "southeastasia", "australiaeast", "centralindia"
    );
    
    private static final Map<String, String> REGION_NAMES = Map.of(
            "eastus", "East US",
            "westus2", "West US 2",
            "westeurope", "West Europe",
            "northeurope", "North Europe",
            "southeastasia", "Southeast Asia",
            "australiaeast", "Australia East",
            "centralindia", "Central India"
    );

    // Static fallbacks
    private static final Map<String, Double> FALLBACK_COMPUTE = Map.of(
            "eastus", 0.096,
            "westus2", 0.096,
            "westeurope", 0.106,
            "northeurope", 0.101,
            "southeastasia", 0.115,
            "australiaeast", 0.120,
            "centralindia", 0.110
    );
    
    private static final Map<String, Double> FALLBACK_STORAGE = Map.of(
            "eastus", 0.018,
            "westus2", 0.018,
            "westeurope", 0.020,
            "northeurope", 0.019,
            "southeastasia", 0.021,
            "australiaeast", 0.022,
            "centralindia", 0.020
    );
    
    private static final Map<String, Double> FALLBACK_EGRESS = Map.of(
            "eastus", 0.087,
            "westus2", 0.087,
            "westeurope", 0.087,
            "northeurope", 0.087,
            "southeastasia", 0.12,
            "australiaeast", 0.19,
            "centralindia", 0.12
    );

    private RegionPricingResponse cached;
    private Instant lastFetch = Instant.EPOCH;
    private static final Duration CACHE_TTL = Duration.ofHours(12);

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public RegionPricingResponse getPricing() {
        if (cached != null && Instant.now().isBefore(lastFetch.plus(CACHE_TTL))) {
            return cached;
        }

        try {
            List<RegionPrice> prices = fetchLivePricing();
            cached = RegionPricingResponse.builder()
                    .regions(prices)
                    .generatedAt(Instant.now())
                    .status("ok")
                    .message("Live Azure Retail Prices API data for D2s_v3 VMs + Standard SSD")
                    .build();
            lastFetch = Instant.now();
            log.info("Azure pricing fetched successfully: {} regions", prices.size());
        } catch (Exception e) {
            log.warn("Azure Retail Prices API fetch failed, using static pricing: {}", e.getMessage());
            cached = buildFallbackPricing();
        }

        return cached;
    }

    private List<RegionPrice> fetchLivePricing() throws Exception {
        Map<String, Double> computePrices = new HashMap<>();
        Map<String, Double> storagePrices = new HashMap<>();

        // Fetch VM pricing (D2s_v3 - general purpose)
        for (String region : TARGET_REGIONS) {
            try {
                Double vmPrice = fetchVmPrice(region, "Standard_D2s_v3");
                if (vmPrice != null && vmPrice > 0) {
                    computePrices.put(region, vmPrice);
                }
            } catch (Exception e) {
                log.debug("Failed to fetch VM price for region {}: {}", region, e.getMessage());
            }
        }

        // Fetch Storage pricing (Standard SSD)
        for (String region : TARGET_REGIONS) {
            try {
                Double storagePrice = fetchStoragePrice(region);
                if (storagePrice != null && storagePrice > 0) {
                    storagePrices.put(region, storagePrice);
                }
            } catch (Exception e) {
                log.debug("Failed to fetch storage price for region {}: {}", region, e.getMessage());
            }
        }

        // Build response
        List<RegionPrice> regionPrices = new ArrayList<>();
        for (String region : TARGET_REGIONS) {
            double compute = computePrices.getOrDefault(region, FALLBACK_COMPUTE.getOrDefault(region, 0.096));
            double storage = storagePrices.getOrDefault(region, FALLBACK_STORAGE.getOrDefault(region, 0.018));
            double egress = FALLBACK_EGRESS.getOrDefault(region, 0.087);

            regionPrices.add(RegionPrice.builder()
                    .cloud("Azure")
                    .region(region)
                    .name(REGION_NAMES.getOrDefault(region, region))
                    .computePerHour(compute)
                    .storagePerGbMonth(storage)
                    .egressPerGb(egress)
                    .currency("USD")
                    .build());
        }

        return regionPrices;
    }

    private Double fetchVmPrice(String region, String vmSize) throws Exception {
        // Build filter for VM pricing
        String filter = String.format(
                "armRegionName eq '%s' and armSkuName eq '%s' and priceType eq 'Consumption' and serviceName eq 'Virtual Machines'",
                region, vmSize
        );
        
        String encodedFilter = URLEncoder.encode(filter, StandardCharsets.UTF_8);
        String url = AZURE_RETAIL_PRICES_API + "?$filter=" + encodedFilter;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        
        if (response.statusCode() == 200) {
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode items = root.get("Items");
            
            if (items != null && items.isArray()) {
                for (JsonNode item : items) {
                    String meterName = item.has("meterName") ? item.get("meterName").asText() : "";
                    // Look for Linux VM pricing (non-Windows, non-Spot)
                    if (!meterName.toLowerCase().contains("windows") && 
                        !meterName.toLowerCase().contains("spot") &&
                        !meterName.toLowerCase().contains("low priority")) {
                        
                        if (item.has("retailPrice")) {
                            double price = item.get("retailPrice").asDouble();
                            if (price > 0) {
                                log.debug("Azure VM price for {} in {}: ${}/hour", vmSize, region, price);
                                return price;
                            }
                        }
                    }
                }
            }
        }
        
        return null;
    }

    private Double fetchStoragePrice(String region) throws Exception {
        // Build filter for Standard SSD storage pricing
        String filter = String.format(
                "armRegionName eq '%s' and serviceName eq 'Storage' and productName eq 'Standard SSD Managed Disks' and meterName eq 'E10 LRS Disk'",
                region
        );
        
        String encodedFilter = URLEncoder.encode(filter, StandardCharsets.UTF_8);
        String url = AZURE_RETAIL_PRICES_API + "?$filter=" + encodedFilter;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        
        if (response.statusCode() == 200) {
            JsonNode root = objectMapper.readTree(response.body());
            JsonNode items = root.get("Items");
            
            if (items != null && items.isArray() && items.size() > 0) {
                JsonNode firstItem = items.get(0);
                if (firstItem.has("retailPrice")) {
                    // E10 is 128GB disk, convert to per-GB price
                    double diskPrice = firstItem.get("retailPrice").asDouble();
                    double perGbPrice = diskPrice / 128.0;
                    log.debug("Azure storage price for {}: ${}/GB/month", region, perGbPrice);
                    return perGbPrice;
                }
            }
        }
        
        return null;
    }

    private RegionPricingResponse buildFallbackPricing() {
        List<RegionPrice> regions = new ArrayList<>();
        
        for (String region : TARGET_REGIONS) {
            regions.add(RegionPrice.builder()
                    .cloud("Azure")
                    .region(region)
                    .name(REGION_NAMES.getOrDefault(region, region))
                    .computePerHour(FALLBACK_COMPUTE.getOrDefault(region, 0.096))
                    .storagePerGbMonth(FALLBACK_STORAGE.getOrDefault(region, 0.018))
                    .egressPerGb(FALLBACK_EGRESS.getOrDefault(region, 0.087))
                    .currency("USD")
                    .build());
        }

        return RegionPricingResponse.builder()
                .regions(regions)
                .generatedAt(Instant.now())
                .status("fallback")
                .message("Using static Azure pricing (API unavailable)")
                .build();
    }
}
