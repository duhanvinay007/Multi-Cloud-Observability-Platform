package com.cloudmetrics.routes;

import com.cloudmetrics.config.properties.MetricsProperties;
import com.cloudmetrics.domain.CloudMetrics;
import com.cloudmetrics.service.MetricsCollector;
import com.cloudmetrics.service.PrometheusMetricsPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.camel.builder.RouteBuilder;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class CloudMetricsRoute extends RouteBuilder {

    private final List<MetricsCollector<?>> metricsCollectors;
    private final PrometheusMetricsPublisher metricsPublisher;
    private final MetricsProperties metricsProperties;

    @Override
    public void configure() throws Exception {

        // Error handling
        onException(Exception.class)
                .handled(true)
                .maximumRedeliveries(metricsProperties.getRetryAttempts())
                .redeliveryDelay(metricsProperties.getRetryDelayMs())
                .log("Error in metrics collection: ${exception.message}")
                .to("direct:handle-error");

        // Main metrics collection route
        from("timer:metrics-collection?period=" + metricsProperties.getCollectionIntervalMs())
                .routeId("cloud-metrics-collection-main")
                .log("=== Starting cloud metrics collection cycle ===")
                .to("direct:collect-all-metrics")
                .to("direct:publish-metrics")
                .log("=== Completed cloud metrics collection cycle ===");

        // Collect all metrics
        from("direct:collect-all-metrics")
                .routeId("collect-all-metrics")
                .process(exchange -> {
                    List<CloudMetrics> allMetrics = new ArrayList<>();

                    for (MetricsCollector<?> collector : metricsCollectors) {
                        try {
                            log.info("Running collector: {}", collector.getCollectorName());
                            List<CloudMetrics> metrics = collector.collect();
                            allMetrics.addAll(metrics);
                            log.info("Collected {} metrics from {}", metrics.size(), collector.getCollectorName());
                        } catch (Exception e) {
                            log.error("Error in collector: {}", collector.getCollectorName(), e);
                        }
                    }

                    exchange.getIn().setBody(allMetrics);
                });

        // Publish metrics to Prometheus
        from("direct:publish-metrics")
                .routeId("publish-metrics")
                .process(exchange -> {
                    @SuppressWarnings("unchecked")
                    List<CloudMetrics> metrics = exchange.getIn().getBody(List.class);
                    metricsPublisher.publishMetrics(metrics);
                });

        // Error handler
        from("direct:handle-error")
                .routeId("error-handler")
                .log("Handling error: ${exception.stacktrace}")
                .setBody(constant("Error handled"));
    }
}
