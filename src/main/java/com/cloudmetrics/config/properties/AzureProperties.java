package com.cloudmetrics.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.List;

@Data
@Validated
@ConfigurationProperties(prefix = "azure")
public class AzureProperties {

    private boolean enabled = false;

    private String subscriptionId;

    private String tenantId;
    private String clientId;
    private String clientSecret;

    private List<String> regions = new ArrayList<>();

    private Compute compute = new Compute();
    private Storage storage = new Storage();
    private Billing billing = new Billing();

    @Data
    public static class Compute {
        private boolean enabled = true;
    }

    @Data
    public static class Storage {
        private boolean enabled = true;
    }

    @Data
    public static class Billing {
        private boolean enabled = true;
        private int forecastDays = 30;
    }
}
