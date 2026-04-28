package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class AzureInstanceDetails {

    private String id;
    private String name;
    private String region;
    private String resourceGroup;
    private String size;
    private String powerState;
    private String privateIp;
    private String publicIp;
    private Map<String, String> tags;
    private List<String> diskIds;
    private Instant collectedAt;
}

