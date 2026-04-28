package com.cloudmetrics.config.properties;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.List;

@Data
@Validated
@ConfigurationProperties(prefix = "gcp")
public class GcpProperties {

    @NotBlank(message = "GCP Project ID is required")
    private String projectId;

    private String billingAccountId;

    private List<String> zones = new ArrayList<>();

    private Compute compute = new Compute();
    private Storage storage = new Storage();
    private Billing billing = new Billing();

    @Data
    public static class Compute {
        private boolean enabled = true;
        @Positive
        private int maxInstances = 1000;
    }

    @Data
    public static class Storage {
        private boolean enabled = true;
        @Positive
        private int maxDisks = 1000;
    }

    @Data
    public static class Billing {
        private boolean enabled = true;
        @Positive
        private int lookbackDays = 7;
        private String billingProjectId;
        private String dataset;
        private String table;
        @Positive
        private int forecastDays = 30;
        private String location;
    }
}
