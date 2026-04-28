package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.Map;

@Data
@Builder
public class DatabaseInstanceDetails {

    private String id;
    private String name;
    private String region;
    private String engine;
    private String engineVersion;
    private String status;
    private String tier;
    private String connectionName;
    private String primaryIpAddress;
    private Map<String, String> labels;
    private String cloudProvider;
    private Instant collectedAt;
}

