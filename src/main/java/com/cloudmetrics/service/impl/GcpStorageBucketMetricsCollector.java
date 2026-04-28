package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.StorageBucketMetrics;
import com.cloudmetrics.service.MetricsCollector;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import com.google.cloud.storage.Bucket;
import io.micrometer.core.annotation.Timed;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class GcpStorageBucketMetricsCollector implements MetricsCollector<StorageBucketMetrics> {

    private final GcpProperties gcpProperties;

    @Override
    @Timed(value = "gcp.storagebucket.collection.time", description = "Time taken to collect storage bucket metrics")
    public List<CloudMetrics> collect() {
        log.info("Starting GCP Storage Bucket metrics collection for project: {}", gcpProperties.getProjectId());

        try {
            StorageBucketMetrics metrics = collectStorageBuckets();
            return convertToCloudMetrics(metrics);
        } catch (Exception e) {
            log.error("Error collecting storage bucket metrics", e);
            throw new MetricsCollectionException("Failed to collect storage bucket metrics", e);
        }
    }

    private StorageBucketMetrics collectStorageBuckets() {
        Instant collectionTime = Instant.now();
        long totalBuckets = 0;
        long totalSizeBytes = 0;

        try {
            Storage storage = StorageOptions.getDefaultInstance().getService();
            Iterable<Bucket> buckets = storage.list().iterateAll();

            for (Bucket bucket : buckets) {
                totalBuckets++;
                // Note: Getting bucket size requires additional API calls per bucket
                // For performance, we're just counting buckets here
            }
        } catch (Exception e) {
            log.warn("Error listing storage buckets, may not have permissions", e);
        }

        return StorageBucketMetrics.builder()
                .totalBuckets(totalBuckets)
                .totalSizeBytes(totalSizeBytes)
                .region("global")
                .storageClass("STANDARD")
                .collectedAt(collectionTime)
                .build();
    }

    private List<CloudMetrics> convertToCloudMetrics(StorageBucketMetrics metrics) {
        List<CloudMetrics> cloudMetrics = new ArrayList<>();

        Map<String, String> labels = Map.of(
                "region", metrics.getRegion(),
                "project", gcpProperties.getProjectId(),
                "cloud", "gcp",
                "storage_class", metrics.getStorageClass()
        );

        cloudMetrics.add(CloudMetrics.builder()
                .metricType("gcp_storage_bucket_count")
                .value((double) metrics.getTotalBuckets())
                .labels(labels)
                .timestamp(metrics.getCollectedAt())
                .unit("count")
                .build());

        cloudMetrics.add(CloudMetrics.builder()
                .metricType("gcp_storage_bucket_size_bytes")
                .value((double) metrics.getTotalSizeBytes())
                .labels(labels)
                .timestamp(metrics.getCollectedAt())
                .unit("bytes")
                .build());

        return cloudMetrics;
    }

    @Override
    public String getCollectorName() {
        return "GCP-StorageBucket-Collector";
    }
}

