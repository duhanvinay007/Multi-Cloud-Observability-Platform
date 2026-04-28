package com.cloudmetrics.service;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.domain.CloudProvider;
import com.cloudmetrics.domain.MetricServiceType;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public interface MetricsCollector<T> {
    List<CloudMetrics> collect();
    String getCollectorName();

    default Optional<CloudProvider> getProvider() {
        String name = getCollectorName();
        for (CloudProvider provider : CloudProvider.values()) {
            if (name.toLowerCase().contains(provider.getDisplayName().toLowerCase())) {
                return Optional.of(provider);
            }
        }
        return Optional.empty();
    }

    default Optional<MetricServiceType> getServiceType() {
        String name = getCollectorName();
        return Arrays.stream(MetricServiceType.values())
                .sorted(Comparator.comparingInt((MetricServiceType type) -> type.getCollectorToken().length()).reversed())
                .filter(serviceType -> name.toLowerCase().contains(serviceType.getCollectorToken().toLowerCase()))
                .findFirst();
    }
}
