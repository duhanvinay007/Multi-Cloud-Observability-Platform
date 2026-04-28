package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class NetworkDetails {

    private String id;
    private String name;
    private String description;
    private String selfLink;
    private String projectId;
    private List<String> subnetworks;
    private boolean autoCreateSubnetworks;
    private Map<String, String> labels;
    private Instant collectedAt;
}

