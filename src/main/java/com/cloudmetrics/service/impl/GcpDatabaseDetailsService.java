package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.DatabaseInstanceDetails;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.auth.oauth2.GoogleCredentials;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class GcpDatabaseDetailsService {

    private final GcpProperties gcpProperties;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public List<DatabaseInstanceDetails> listInstances() {
        List<DatabaseInstanceDetails> instances = new ArrayList<>();

        String projectId = gcpProperties.getProjectId();
        if (projectId == null || projectId.isEmpty()) {
            log.warn("GCP project ID is not configured for database details");
            return instances;
        }

        try {
            GoogleCredentials credentials = GoogleCredentials.getApplicationDefault()
                    .createScoped(List.of("https://www.googleapis.com/auth/cloud-platform"));
            credentials.refreshIfExpired();

            String accessToken = credentials.getAccessToken() != null
                    ? credentials.getAccessToken().getTokenValue()
                    : null;
            if (accessToken == null) {
                credentials.refresh();
                accessToken = credentials.getAccessToken() != null
                        ? credentials.getAccessToken().getTokenValue()
                        : null;
            }
            if (accessToken == null) {
                log.warn("Unable to obtain access token for Cloud SQL Admin API (details)");
                return instances;
            }

            HttpClient client = HttpClient.newHttpClient();

            String baseUrl = "https://sqladmin.googleapis.com/sql/v1beta4/projects/" + projectId + "/instances";
            String pageToken = null;
            Instant collectedAt = Instant.now();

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

                HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) {
                    log.warn("Cloud SQL Admin API returned status {} for details", response.statusCode());
                    break;
                }

                JsonNode root = objectMapper.readTree(response.body());
                JsonNode items = root.get("items");
                if (items != null && items.isArray()) {
                    for (JsonNode node : items) {
                        instances.add(toDetails(node, collectedAt));
                    }
                }

                JsonNode nextTokenNode = root.get("nextPageToken");
                pageToken = nextTokenNode != null ? nextTokenNode.asText(null) : null;
            } while (pageToken != null && !pageToken.isEmpty());

            log.info("Collected detailed information for {} GCP database instances", instances.size());
        } catch (IOException | InterruptedException e) {
            log.warn("Error collecting GCP database instance details", e);
        }

        return instances;
    }

    private DatabaseInstanceDetails toDetails(JsonNode node, Instant collectedAt) {
        String name = node.path("name").asText();
        String region = node.path("region").asText("global");
        String dbVersion = node.path("databaseVersion").asText("UNKNOWN");
        String tier = node.path("settings").path("tier").asText("UNKNOWN");
        String state = node.path("state").asText("UNKNOWN");
        String connectionName = node.path("connectionName").asText(null);

        String primaryIp = null;
        JsonNode ipAddresses = node.get("ipAddresses");
        if (ipAddresses != null && ipAddresses.isArray() && ipAddresses.size() > 0) {
            primaryIp = ipAddresses.get(0).path("ipAddress").asText(null);
        }

        Map<String, String> labels = new HashMap<>();
        JsonNode userLabels = node.path("settings").path("userLabels");
        if (userLabels.isObject()) {
            userLabels.fields().forEachRemaining(entry ->
                    labels.put(entry.getKey(), entry.getValue().asText()));
        }

        return DatabaseInstanceDetails.builder()
                .id(node.path("selfLink").asText(name))
                .name(name)
                .region(region)
                .engine("cloudsql")
                .engineVersion(dbVersion)
                .status(state)
                .tier(tier)
                .connectionName(connectionName)
                .primaryIpAddress(primaryIp)
                .labels(labels)
                .cloudProvider("gcp")
                .collectedAt(collectedAt)
                .build();
    }
}
