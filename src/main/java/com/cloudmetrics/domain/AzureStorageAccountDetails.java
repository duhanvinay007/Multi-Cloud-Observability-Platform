package com.cloudmetrics.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AzureStorageAccountDetails {
    private String id;
    private String name;
    private String resourceGroup;
    private String region;
    private String kind;
    private String skuName;
    private String tier;
    private String provisioningState;
    private String primaryLocation;
    private String secondaryLocation;
    private String statusOfPrimary;
    private String statusOfSecondary;
    private Map<String, String> endpoints;
    private Boolean httpsOnly;
    private Boolean isHnsEnabled;
    private Boolean allowBlobPublicAccess;
    private String minimumTlsVersion;
    private Map<String, String> tags;
}
