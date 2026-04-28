package com.cloudmetrics.service;

import com.cloudmetrics.domain.pricing.RegionPrice;
import com.cloudmetrics.domain.pricing.RegionPricingResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
public class GcpCatalogPricingService {

    private static final String COMPUTE_ENGINE_SERVICE = "services/6F81-5844-456A"; // Compute Engine
    private static final List<String> TARGET_REGIONS = List.of("us-central1", "europe-west1", "asia-south1", "australia-southeast1");
    private static final Map<String, String> REGION_NAMES = Map.of(
            "us-central1", "Iowa",
            "europe-west1", "Belgium",
            "asia-south1", "Mumbai",
            "australia-southeast1", "Sydney"
    );

    // Static fallbacks (match previous UI defaults)
    private static final Map<String, Double> FALLBACK_COMPUTE = Map.of(
            "us-central1", 0.094,
            "europe-west1", 0.104,
            "asia-south1", 0.122,
            "australia-southeast1", 0.146
    );
    private static final Map<String, Double> FALLBACK_STORAGE = Map.of(
            "us-central1", 0.020,
            "europe-west1", 0.0205,
            "asia-south1", 0.021,
            "australia-southeast1", 0.022
    );
    private static final Map<String, Double> FALLBACK_EGRESS = Map.of(
            "us-central1", 0.12,
            "europe-west1", 0.14,
            "asia-south1", 0.14,
            "australia-southeast1", 0.19
    );

    private RegionPricingResponse cached;
    private Instant lastFetch = Instant.EPOCH;
    private static final Duration CACHE_TTL = Duration.ofHours(12);
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public synchronized RegionPricingResponse getPricing() {
        if (cached != null && Instant.now().isBefore(lastFetch.plus(CACHE_TTL))) {
            return cached;
        }
        try {
            RegionPricingResponse fresh = fetchFromCatalog();
            cached = fresh;
            lastFetch = Instant.now();
            return fresh;
        } catch (Exception ex) {
            log.warn("Falling back to static GCP pricing, catalog fetch failed: {}", ex.getMessage());
            return buildFallback("fallback", "Catalog fetch failed, using static pricing");
        }
    }

    private RegionPricingResponse fetchFromCatalog() throws IOException, InterruptedException {
        Map<String, Double> corePrices = new HashMap<>();
        Map<String, Double> ramPrices = new HashMap<>();
        Map<String, Double> storagePrices = new HashMap<>();

        String authHeader = fetchAuthHeader();
        String pageToken = "";
        int safety = 0;
        do {
            String uri = "https://cloudbilling.googleapis.com/v1/%s/skus?currencyCode=USD&pageSize=5000%s"
                    .formatted(COMPUTE_ENGINE_SERVICE, pageToken.isEmpty() ? "" : "&pageToken=" + pageToken);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(uri))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", authHeader)
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() >= 400) {
                throw new IOException("Catalog HTTP " + response.statusCode() + ": " + response.body());
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode skus = root.path("skus");
            if (skus.isArray()) {
                for (JsonNode sku : skus) {
                    String description = sku.path("description").asText("").toLowerCase();
                    Set<String> regions = objectMapper.convertValue(sku.path("serviceRegions"), Set.class);

                    if (description.contains("e2 instance core")) {
                        double price = extractRestUnitPriceUsd(sku);
                        pushIfRegionMatches(corePrices, regions, price);
                    } else if (description.contains("e2 instance ram")) {
                        double price = extractRestUnitPriceUsd(sku);
                        pushIfRegionMatches(ramPrices, regions, price);
                    } else if (description.contains("pd standard provisioned space")) {
                        double price = extractRestUnitPriceUsd(sku);
                        pushIfRegionMatches(storagePrices, regions, price);
                    }
                }
            }
            pageToken = root.path("nextPageToken").asText("");
        } while (!pageToken.isEmpty() && ++safety < 10);

        List<RegionPrice> regions = new ArrayList<>();
        for (String region : TARGET_REGIONS) {
            double core = corePrices.getOrDefault(region, FALLBACK_COMPUTE.getOrDefault(region, 0.0) / 2); // per vCPU
            double ram = ramPrices.getOrDefault(region, FALLBACK_COMPUTE.getOrDefault(region, 0.0) / 8); // rough split if missing
            double storage = storagePrices.getOrDefault(region, FALLBACK_STORAGE.getOrDefault(region, 0.0));

            double computePerHour = 2 * core + 8 * ram; // e2-standard-2 is 2 vCPU / 8 GB
            double egress = FALLBACK_EGRESS.getOrDefault(region, 0.12); // keep static for now

            regions.add(RegionPrice.builder()
                    .cloud("GCP")
                    .region(region)
                    .name(REGION_NAMES.getOrDefault(region, region))
                    .computePerHour(round(computePerHour))
                    .storagePerGbMonth(round(storage))
                    .egressPerGb(round(egress))
                    .currency("USD")
                    .build());
        }

        return RegionPricingResponse.builder()
                .regions(regions)
                .generatedAt(Instant.now())
                .status("ok")
                .message("Live GCP catalog pricing for E2 standard + PD standard; egress static")
                .build();
    }

    private void pushIfRegionMatches(Map<String, Double> target, Set<String> skuRegions, double price) {
        for (String region : TARGET_REGIONS) {
            if (skuRegions.contains(region)) {
                target.put(region, price);
            }
        }
    }

    private double round(double value) {
        return Math.round(value * 1_000_000d) / 1_000_000d;
    }

    private RegionPricingResponse buildFallback(String status, String message) {
        List<RegionPrice> regions = new ArrayList<>();
        for (String region : TARGET_REGIONS) {
            regions.add(RegionPrice.builder()
                    .cloud("GCP")
                    .region(region)
                    .name(REGION_NAMES.getOrDefault(region, region))
                    .computePerHour(FALLBACK_COMPUTE.getOrDefault(region, 0.0))
                    .storagePerGbMonth(FALLBACK_STORAGE.getOrDefault(region, 0.0))
                    .egressPerGb(FALLBACK_EGRESS.getOrDefault(region, 0.0))
                    .currency("USD")
                    .build());
        }
        return RegionPricingResponse.builder()
                .regions(regions)
                .generatedAt(Instant.now())
                .status(status)
                .message(message)
                .build();
    }

    private double extractRestUnitPriceUsd(JsonNode sku) {
        JsonNode pricing = sku.path("pricingInfo");
        if (!pricing.isArray() || pricing.isEmpty()) {
            return 0.0;
        }
        JsonNode expr = pricing.get(0).path("pricingExpression");
        JsonNode tiers = expr.path("tieredRates");
        if (!tiers.isArray() || tiers.isEmpty()) {
            return 0.0;
        }
        JsonNode money = tiers.get(0).path("unitPrice");
        double units = money.path("units").asDouble(0.0);
        double nanos = money.path("nanos").asDouble(0.0);
        return units + nanos / 1_000_000_000.0;
    }

    private String fetchAuthHeader() throws IOException {
        GoogleCredentials credentials = GoogleCredentials.getApplicationDefault()
                .createScoped("https://www.googleapis.com/auth/cloud-billing");
        credentials.refreshIfExpired();
        AccessToken token = credentials.getAccessToken();
        if (token == null) {
            throw new IOException("Unable to obtain access token for Cloud Billing");
        }
        return "Bearer " + token.getTokenValue();
    }
}
