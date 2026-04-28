package com.cloudmetrics.domain;

import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class DiskDetails {

    private String id;
    private String name;
    private String zone;
    private String type;
    private Long sizeGb;
    private String status;
    private List<String> users;
    private Map<String, String> labels;
    private Instant collectedAt;
}
