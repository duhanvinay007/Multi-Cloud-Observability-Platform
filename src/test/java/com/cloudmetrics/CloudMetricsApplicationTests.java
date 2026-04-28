package com.cloudmetrics;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    classes = CloudMetricsApplication.class
)
@ComponentScan(
    basePackages = "com.cloudmetrics",
    excludeFilters = @ComponentScan.Filter(
        type = FilterType.REGEX,
        pattern = "com\\.cloudmetrics\\.service\\.impl\\..*Collector|com\\.cloudmetrics\\.config\\.GcpClientConfiguration"
    )
)
@TestPropertySource(properties = {
    "gcp.project-id=test-project",
    "gcp.compute.enabled=false",
    "gcp.storage.enabled=false",
    "camel.springboot.auto-startup=false"
})
class CloudMetricsApplicationTests {

    @Test
    void contextLoads() {
        // Test verifies that Spring context loads successfully
        // GCP collectors are excluded to avoid requiring GCP credentials
    }

}
