package com.cloudmetrics.config;
import com.google.cloud.compute.v1.DisksClient;
import com.google.cloud.compute.v1.ForwardingRulesClient;
import com.google.cloud.compute.v1.InstancesClient;
import com.google.cloud.compute.v1.NetworksClient;
import com.google.cloud.monitoring.v3.MetricServiceClient;
import com.google.cloud.bigquery.BigQuery;
import com.google.cloud.bigquery.BigQueryOptions;
import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.config.properties.MetricsProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;

@Slf4j
@Configuration
@EnableConfigurationProperties({GcpProperties.class, MetricsProperties.class})
@org.springframework.context.annotation.Profile("!test")
public class GcpClientConfiguration {

    @Bean
    public InstancesClient instancesClient() throws IOException {
        log.info("Initializing GCP Instances Client");
        return InstancesClient.create();
    }

    @Bean
    public DisksClient disksClient() throws IOException {
        log.info("Initializing GCP Disks Client");
        return DisksClient.create();
    }

    @Bean
    public ForwardingRulesClient forwardingRulesClient() throws IOException {
        log.info("Initializing GCP Forwarding Rules Client");
        return ForwardingRulesClient.create();
    }

    @Bean
    public NetworksClient networksClient() throws IOException {
        log.info("Initializing GCP Networks Client");
        return NetworksClient.create();
    }


    @Bean
    @ConditionalOnProperty(
        name = "gcp.billing.enabled",
        havingValue = "true",
        matchIfMissing = false
    )
    public MetricServiceClient metricServiceClient() throws IOException {
        log.info("Initializing GCP Metric Service Client");
        return MetricServiceClient.create();
    }

    @Bean
    @ConditionalOnProperty(
        name = "gcp.billing.enabled",
        havingValue = "true",
        matchIfMissing = false
    )
    public BigQuery bigQuery(GcpProperties gcpProperties) {
        String projectId = gcpProperties.getBilling().getBillingProjectId();
        if (projectId == null || projectId.isBlank()) {
            projectId = gcpProperties.getProjectId();
        }
        log.info("Initializing BigQuery client for billing project {}", projectId);
        return BigQueryOptions.newBuilder().setProjectId(projectId).build().getService();
    }
}
