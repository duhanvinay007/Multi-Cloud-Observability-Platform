package com.cloudmetrics.service.impl;

import com.cloudmetrics.domain.DatabaseInstanceDetails;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class AzureDatabaseDetailsService {

    public List<DatabaseInstanceDetails> listInstances() {
        Instant now = Instant.now();

        return List.of(
                DatabaseInstanceDetails.builder()
                        .id("azure-sql-1")
                        .name("az-sql-primary")
                        .region("eastus")
                        .engine("azuresql")
                        .engineVersion("v12")
                        .status("Online")
                        .tier("Standard S2")
                        .connectionName("az-sql-primary.database.windows.net")
                        .primaryIpAddress(null)
                        .labels(Map.of("env", "prod"))
                        .cloudProvider("azure")
                        .collectedAt(now)
                        .build(),
                DatabaseInstanceDetails.builder()
                        .id("azure-sql-2")
                        .name("az-sql-reporting")
                        .region("eastus")
                        .engine("azuresql")
                        .engineVersion("v12")
                        .status("Online")
                        .tier("Standard S1")
                        .connectionName("az-sql-reporting.database.windows.net")
                        .primaryIpAddress(null)
                        .labels(Map.of("env", "staging"))
                        .cloudProvider("azure")
                        .collectedAt(now)
                        .build()
        );
    }
}

