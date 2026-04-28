package com.cloudmetrics.service;

import com.cloudmetrics.domain.CloudMetrics;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrometheusMetricsPublisher {

    private final MeterRegistry meterRegistry;
    private final Map<String, Gauge> registeredGauges = new ConcurrentHashMap<>();
    private final Map<String, Double> metricValues = new ConcurrentHashMap<>();

    public void publishMetrics(List<CloudMetrics> metrics) {
        log.debug("Publishing {} metrics to Prometheus", metrics.size());

        // Snapshot of all gauge keys seen in this collection cycle
        Set<String> currentGaugeKeys = metrics.stream()
                .map(this::buildGaugeKey)
                .collect(Collectors.toSet());

        // For any previously known gauge that is not present now,
        // set its value to 0 so deleted resources stop showing stale counts.
        metricValues.keySet().stream()
                .filter(existingKey -> !currentGaugeKeys.contains(existingKey))
                .forEach(staleKey -> metricValues.put(staleKey, 0.0));

        metrics.forEach(this::publishMetric);

        log.info("Successfully published {} metrics", metrics.size());
    }

    private void publishMetric(CloudMetrics metric) {
        String gaugeKey = buildGaugeKey(metric);
        
        // Update the metric value
        metricValues.put(gaugeKey, metric.getValue());

        // Register gauge if not already registered
        registeredGauges.computeIfAbsent(gaugeKey, k ->
                Gauge.builder(metric.getMetricType(), () -> metricValues.getOrDefault(gaugeKey, 0.0))
                        .description("Cloud metric: " + metric.getMetricType())
                        .tags(convertLabelsToTags(metric.getLabels()))
                        .register(meterRegistry)
        );
    }

    private String buildGaugeKey(CloudMetrics metric) {
        String labelsStr = metric.getLabels().entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .sorted()
                .collect(Collectors.joining(","));
        return metric.getMetricType() + "{" + labelsStr + "}";
    }

    private List<Tag> convertLabelsToTags(Map<String, String> labels) {
        return labels.entrySet().stream()
                .map(e -> Tag.of(e.getKey(), e.getValue()))
                .collect(Collectors.toList());
    }
}
