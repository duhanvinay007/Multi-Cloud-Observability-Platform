package com.cloudmetrics.service;

import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.CloudProvider;
import com.cloudmetrics.domain.MetricServiceType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CloudMetricsQueryService {

    private final List<MetricsCollector<?>> metricsCollectors;

    public List<CloudMetrics> collectAll() {
        return collectFrom(metricsCollectors);
    }

    public List<CloudMetrics> collectByProvider(CloudProvider provider) {
        return collectFrom(metricsCollectors.stream()
                .filter(collector -> collector.getProvider()
                        .map(provider::equals)
                        .orElse(false))
                .toList());
    }

    public List<CloudMetrics> collectByProviderAndService(CloudProvider provider, MetricServiceType serviceType) {
        return collectFrom(metricsCollectors.stream()
                .filter(collector -> collector.getProvider()
                        .map(provider::equals)
                        .orElse(false))
                .filter(collector -> collector.getServiceType()
                        .map(serviceType::equals)
                        .orElse(false))
                .toList());
    }

    public List<CloudMetrics> collectByService(MetricServiceType serviceType) {
        return collectFrom(metricsCollectors.stream()
                .filter(collector -> collector.getServiceType()
                        .map(serviceType::equals)
                        .orElse(false))
                .toList());
    }

    public List<String> getCollectorNames() {
        return metricsCollectors.stream()
                .map(MetricsCollector::getCollectorName)
                .toList();
    }

    private List<CloudMetrics> collectFrom(List<MetricsCollector<?>> collectors) {
        List<CloudMetrics> metrics = new ArrayList<>();

        for (MetricsCollector<?> collector : collectors) {
            try {
                metrics.addAll(collector.collect());
            } catch (Exception e) {
                log.error("Error collecting metrics from {}", collector.getCollectorName(), e);
            }
        }

        return metrics;
    }
}
