package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.NetworkDetails;
import com.google.cloud.compute.v1.Network;
import com.google.cloud.compute.v1.NetworksClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(NetworksClient.class)
public class GcpNetworkDetailsService {

    private final NetworksClient networksClient;
    private final GcpProperties gcpProperties;

    public List<NetworkDetails> listNetworks() {
        List<NetworkDetails> details = new ArrayList<>();
        Instant collectedAt = Instant.now();

        NetworksClient.ListPagedResponse response =
                networksClient.list(gcpProperties.getProjectId());

        for (Network network : response.iterateAll()) {
            details.add(NetworkDetails.builder()
                    .id(String.valueOf(network.getId()))
                    .name(network.getName())
                    .description(network.getDescription())
                    .selfLink(network.getSelfLink())
                    .projectId(gcpProperties.getProjectId())
                    .subnetworks(new ArrayList<>(network.getSubnetworksList()))
                    .autoCreateSubnetworks(network.getAutoCreateSubnetworks())
                    .labels(new HashMap<>())
                    .collectedAt(collectedAt)
                    .build());
        }

        log.info("Collected detailed information for {} GCP networks", details.size());
        return details;
    }
}
