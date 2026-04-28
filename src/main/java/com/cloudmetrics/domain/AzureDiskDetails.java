package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class AzureDiskDetails {

    private String id;
    private String name;
    private String region;
    private String resourceGroup;
    private String type;
    private Long sizeGb;
    private Map<String, String> tags;
    private Instant collectedAt;
}
