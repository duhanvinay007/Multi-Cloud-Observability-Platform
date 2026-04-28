package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.DatabaseMetrics;
import com.cloudmetrics.service.MetricsCollector;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

@Slf4j
@Service
@RequiredArgsConstructor
public class GcpDatabaseMetricsCollector implements MetricsCollector<DatabaseMetrics> {

    private final GcpProperties gcpProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Timed(value = "gcp.database.collection.time", description = "Time taken to collect database metrics")
    public List<CloudMetrics> collect() {
        log.info("Starting GCP Database metrics collection for project: {}", gcpProperties.getProjectId());

        try {
            Map<String, DatabaseMetrics> metricsByRegion = collectInstancesByRegion();
            return convertToCloudMetrics(metricsByRegion);
        } catch (Exception e) {
            log.error("Error collecting GCP database metrics", e);
            throw new MetricsCollectionException("Failed to collect database metrics", e);
        }
    }

    private Map<String, DatabaseMetrics> collectInstancesByRegion() throws IOException, InterruptedException {
        Map<String, DatabaseMetrics> metricsMap = new HashMap<>();
        Instant collectedAt = Instant.now();

        String projectId = gcpProperties.getProjectId();
        if (projectId == null || projectId.isEmpty()) {
            log.warn("GCP project ID is not configured for database metrics");
            return metricsMap;
        }

        String accessToken = getAccessToken();
        if (accessToken == null) {
            log.warn("Unable to obtain access token for Cloud SQL Admin API");
            return metricsMap;
        }

        HttpClient httpClient = HttpClient.newHttpClient();
        String baseUrl = "https://sqladmin.googleapis.com/sql/v1beta4/projects/" + projectId + "/instances";

        String pageToken = null;
        do {
            String url = baseUrl;
            if (pageToken != null && !pageToken.isEmpty()) {
                String encoded = URLEncoder.encode(pageToken, StandardCharsets.UTF_8);
                url = baseUrl + "?pageToken=" + encoded;
            }

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                log.warn("Cloud SQL Admin API returned non-200 status: {}", response.statusCode());
                break;
            }

            JsonNode root = objectMapper.readTree(response.body());
            JsonNode items = root.get("items");
            if (items != null && items.isArray()) {
                for (JsonNode instance : items) {
                    String region = instance.path("region").asText("global");

                    DatabaseMetrics metrics = metricsMap.computeIfAbsent(region, r -> DatabaseMetrics.builder()
                            .region(r)
                            .databaseType("cloudsql")
                            .totalDatabases(0L)
                            .runningDatabases(0L)
                            .stoppedDatabases(0L)
                            .collectedAt(collectedAt)
                            .build());

                    metrics.setTotalDatabases(metrics.getTotalDatabases() + 1);

                    String state = instance.path("state").asText();
                    if ("RUNNABLE".equalsIgnoreCase(state)) {
                        metrics.setRunningDatabases(metrics.getRunningDatabases() + 1);
                    } else {
                        metrics.setStoppedDatabases(metrics.getStoppedDatabases() + 1);
                    }
                }
            }

            JsonNode nextTokenNode = root.get("nextPageToken");
            pageToken = nextTokenNode != null ? nextTokenNode.asText(null) : null;
        } while (pageToken != null && !pageToken.isEmpty());

        log.info("Collected GCP database metrics from {} regions", metricsMap.size());
        return metricsMap;
    }

    private String getAccessToken() throws IOException {
        GoogleCredentials credentials = GoogleCredentials.getApplicationDefault()
                .createScoped(List.of("https://www.googleapis.com/auth/cloud-platform"));
        credentials.refreshIfExpired();

        AccessToken token = credentials.getAccessToken();
        if (token == null) {
            credentials.refresh();
            token = credentials.getAccessToken();
        }
        return token != null ? token.getTokenValue() : null;
    }

    private List<CloudMetrics> convertToCloudMetrics(Map<String, DatabaseMetrics> metricsByRegion) {
        List<CloudMetrics> cloudMetrics = new ArrayList<>();

        metricsByRegion.forEach((region, metrics) -> {
            Map<String, String> labels = Map.of(
                    "region", region,
                    "database_type", metrics.getDatabaseType(),
                    "project", gcpProperties.getProjectId(),
                    "cloud", "gcp"
            );

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("gcp_database_instances_total")
                    .value((double) metrics.getTotalDatabases())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("gcp_database_instances_running")
                    .value((double) metrics.getRunningDatabases())
                    .labels(labels)
                    .timestamp(metrics.getCollectedAt())
                    .unit("count")
                    .build());

            cloudMetrics.add(CloudMetrics.builder()
                    .metricType("gcp_database_instances_stopped")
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
        return "GCP-Database-Collector";
    }
}
