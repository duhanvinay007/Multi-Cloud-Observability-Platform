package com.cloudmetrics.service.impl;

import com.azure.core.credential.AccessToken;
import com.azure.core.credential.TokenCredential;
import com.azure.core.credential.TokenRequestContext;
import com.cloudmetrics.config.properties.AzureProperties;
import com.cloudmetrics.domain.cost.CostBreakdownItem;
import com.cloudmetrics.domain.cost.CostSummary;
import com.cloudmetrics.domain.cost.CostTimeSeriesPoint;
import com.cloudmetrics.service.CostService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "azure", name = "enabled", havingValue = "true")
public class AzureCostService implements CostService {

    private static final String SCOPE = "https://management.azure.com/.default";
    private static final String API_VERSION = "2023-03-01";
    private static final int MAX_RETRIES = 3;
    private static final long INITIAL_BACKOFF_MS = 2000; // 2 seconds

    private final TokenCredential tokenCredential;
    private final AzureProperties azureProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Override
    public String getCloud() {
        return "azure";
    }

    @Override
    public CostSummary getCostSummary() {
        AzureProperties.Billing billing = azureProperties.getBilling();
        if (billing == null || !billing.isEnabled()) {
            return CostSummary.builder()
                    .cloud("azure")
                    .status("Azure billing disabled")
                    .build();
        }

        if (!StringUtils.hasText(azureProperties.getSubscriptionId())) {
            return CostSummary.builder()
                    .cloud("azure")
                    .status("Set azure.subscription-id to enable cost data")
                    .build();
        }

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate periodStart = today.withDayOfMonth(1);

        try {
            AccessToken token = tokenCredential
                    .getToken(new TokenRequestContext().addScopes(SCOPE))
                    .block(Duration.ofSeconds(15));

            if (token == null) {
                throw new IllegalStateException("Unable to fetch Azure access token");
            }

            String uri = String.format("https://management.azure.com/subscriptions/%s/providers/Microsoft.CostManagement/query?api-version=%s",
                    azureProperties.getSubscriptionId(), API_VERSION);

            String body = objectMapper.writeValueAsString(buildRequestBody());
            log.debug("Azure cost request payload: {}", body);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(uri))
                    .header("Authorization", "Bearer " + token.getToken())
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(20))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> response = executeWithRetry(request, token);
            if (response == null) {
                return CostSummary.builder()
                        .cloud("azure")
                        .status("Azure Cost API rate limited (429) after " + MAX_RETRIES + " retries. Please try again later.")
                        .build();
            }

            if (response.statusCode() >= 400) {
                throw new IllegalStateException("Azure cost API returned " + response.statusCode() + ": " + response.body());
            }

            AzureCostAggregation aggregation = parseResponse(response.body());
            double total = aggregation.daily.values().stream().mapToDouble(Double::doubleValue).sum();
            double dailyAverage = aggregation.daily.isEmpty() ? 0 : total / aggregation.daily.size();
            double forecast = dailyAverage * today.lengthOfMonth();
            String currency = aggregation.currency == null ? "USD" : aggregation.currency;

            List<CostTimeSeriesPoint> daily = aggregation.daily.entrySet().stream()
                    .map(entry -> CostTimeSeriesPoint.builder()
                            .date(entry.getKey())
                            .amount(entry.getValue())
                            .currency(currency)
                            .build())
                    .collect(Collectors.toList());

            List<CostBreakdownItem> topServices = toBreakdownList(aggregation.serviceCosts, currency);
            List<CostBreakdownItem> topGroups = toBreakdownList(aggregation.groupCosts, currency);

            return CostSummary.builder()
                    .cloud("azure")
                    .periodStart(periodStart)
                    .periodEnd(today)
                    .totalAmount(total)
                    .forecastAmount(forecast)
                    .dailyAverage(dailyAverage)
                    .currency(currency)
                    .dailyCosts(daily)
                    .topServices(topServices)
                    .topProjects(topGroups)
                    .status("ok")
                    .build();
        } catch (Exception ex) {
            log.error("Failed to fetch Azure cost data", ex);
            return CostSummary.builder()
                    .cloud("azure")
                    .status("Failed to fetch Azure cost data: " + ex.getMessage())
                    .build();
        }
    }

    /**
     * Executes HTTP request with exponential backoff retry for 429 rate limiting.
     * Returns null if all retries exhausted due to rate limiting.
     */
    private HttpResponse<String> executeWithRetry(HttpRequest request, AccessToken token) throws Exception {
        int attempt = 0;
        long backoffMs = INITIAL_BACKOFF_MS;
        
        while (attempt < MAX_RETRIES) {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() != 429) {
                return response;
            }
            
            attempt++;
            if (attempt >= MAX_RETRIES) {
                log.warn("Azure Cost API rate limited after {} retries", MAX_RETRIES);
                return null;
            }
            
            // Check for Retry-After header
            String retryAfter = response.headers().firstValue("Retry-After").orElse(null);
            long waitMs = backoffMs;
            if (retryAfter != null) {
                try {
                    waitMs = Long.parseLong(retryAfter) * 1000;
                } catch (NumberFormatException e) {
                    // Use default backoff
                }
            }
            
            log.info("Azure Cost API rate limited (429). Retrying in {}ms (attempt {}/{})", waitMs, attempt, MAX_RETRIES);
            Thread.sleep(waitMs);
            
            // Exponential backoff for next attempt
            backoffMs = Math.min(backoffMs * 2, 30000); // Max 30 seconds
            
            // Rebuild request with potentially refreshed token
            request = HttpRequest.newBuilder()
                    .uri(request.uri())
                    .header("Authorization", "Bearer " + token.getToken())
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(20))
                    .POST(request.bodyPublisher().orElse(HttpRequest.BodyPublishers.noBody()))
                    .build();
        }
        
        return null;
    }

    private Map<String, Object> buildRequestBody() {
        Map<String, Object> payload = new HashMap<>();
        payload.put("type", "Usage");
        payload.put("timeframe", "BillingMonthToDate");

        Map<String, Object> dataset = new LinkedHashMap<>();
        dataset.put("granularity", "Daily");

        Map<String, Object> aggregation = Map.of(
                "totalCost", Map.of("name", "PreTaxCost", "function", "Sum")
        );
        dataset.put("aggregation", aggregation);

        List<Map<String, String>> grouping = new ArrayList<>();
        grouping.add(Map.of("type", "Dimension", "name", "ServiceName"));
        grouping.add(Map.of("type", "Dimension", "name", "ResourceGroupName"));
        dataset.put("grouping", grouping);

        payload.put("dataset", dataset);
        return payload;
    }

    private AzureCostAggregation parseResponse(String body) throws Exception {
        JsonNode root = objectMapper.readTree(body);
        JsonNode columns = root.path("columns");
        JsonNode rows = root.path("rows");

        Map<String, Integer> idx = new HashMap<>();
        for (int i = 0; i < columns.size(); i++) {
            String name = columns.get(i).path("name").asText();
            idx.put(name, i);
        }

        Map<LocalDate, Double> daily = new TreeMap<>();
        Map<String, Double> services = new HashMap<>();
        Map<String, Double> groups = new HashMap<>();
        String currency = null;

        for (JsonNode row : rows) {
            LocalDate date = parseDate(row, idx.getOrDefault("UsageDate", -1));
            double cost = parseDouble(row, idx.getOrDefault("totalCost", -1));
            String service = parseString(row, idx.getOrDefault("ServiceName", -1), "Unknown Service");
            String group = parseString(row, idx.getOrDefault("ResourceGroupName", -1), "Unknown Group");
            String rowCurrency = parseString(row, idx.getOrDefault("Currency", -1), null);
            if (currency == null && rowCurrency != null) {
                currency = rowCurrency;
            }

            if (date != null) {
                daily.merge(date, cost, Double::sum);
            }
            services.merge(service, cost, Double::sum);
            groups.merge(group, cost, Double::sum);
        }

        return new AzureCostAggregation(daily, services, groups, currency);
    }

    private LocalDate parseDate(JsonNode row, int index) {
        if (index < 0 || row.size() <= index) {
            return null;
        }
        String value = row.get(index).asText(null);
        return value == null ? null : LocalDate.parse(value);
    }

    private double parseDouble(JsonNode row, int index) {
        if (index < 0 || row.size() <= index) {
            return 0;
        }
        return row.get(index).asDouble(0);
    }

    private String parseString(JsonNode row, int index, String defaultValue) {
        if (index < 0 || row.size() <= index) {
            return defaultValue;
        }
        String val = row.get(index).asText();
        return val == null || val.isBlank() ? defaultValue : val;
    }

    private List<CostBreakdownItem> toBreakdownList(Map<String, Double> source, String currency) {
        return source.entrySet().stream()
                .sorted(Map.Entry.<String, Double>comparingByValue().reversed())
                .limit(5)
                .map(entry -> CostBreakdownItem.builder()
                        .name(entry.getKey())
                        .amount(entry.getValue())
                        .currency(currency)
                        .build())
                .collect(Collectors.toList());
    }

    private record AzureCostAggregation(Map<LocalDate, Double> daily,
                                        Map<String, Double> serviceCosts,
                                        Map<String, Double> groupCosts,
                                        String currency) {
    }
}
