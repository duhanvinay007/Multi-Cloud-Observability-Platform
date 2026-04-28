package com.cloudmetrics.config;

import com.azure.core.credential.TokenCredential;
import com.azure.core.management.profile.AzureProfile;
import com.azure.identity.ClientSecretCredentialBuilder;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.azure.resourcemanager.AzureResourceManager;
import com.cloudmetrics.config.properties.AzureProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.util.StringUtils;

@Slf4j
@Configuration
@EnableConfigurationProperties(AzureProperties.class)
@Profile("!test")
public class AzureClientConfiguration {

    @Bean
    @ConditionalOnProperty(prefix = "azure", name = "enabled", havingValue = "true")
    public TokenCredential azureTokenCredential(AzureProperties azureProperties) {
        return buildCredential(azureProperties);
    }

    @Bean
    @ConditionalOnProperty(prefix = "azure", name = "enabled", havingValue = "true")
    public AzureResourceManager azureResourceManager(AzureProperties azureProperties, TokenCredential credential) {
        log.info("Initializing Azure Resource Manager client");

        if (!StringUtils.hasText(azureProperties.getSubscriptionId())) {
            throw new IllegalStateException("azure.subscription-id must be provided when azure metrics are enabled");
        }

        AzureProfile profile;

        if (StringUtils.hasText(azureProperties.getTenantId())) {
            profile = new AzureProfile(azureProperties.getTenantId(), azureProperties.getSubscriptionId(), com.azure.core.management.AzureEnvironment.AZURE);
        } else {
            profile = new AzureProfile(com.azure.core.management.AzureEnvironment.AZURE);
        }

        return AzureResourceManager
                .authenticate(credential, profile)
                .withSubscription(azureProperties.getSubscriptionId());
    }

    private TokenCredential buildCredential(AzureProperties azureProperties) {
        if (StringUtils.hasText(azureProperties.getClientId())
                && StringUtils.hasText(azureProperties.getClientSecret())
                && StringUtils.hasText(azureProperties.getTenantId())) {
            log.info("Using ClientSecretCredential for Azure authentication");
            return new ClientSecretCredentialBuilder()
                    .clientId(azureProperties.getClientId())
                    .clientSecret(azureProperties.getClientSecret())
                    .tenantId(azureProperties.getTenantId())
                    .build();
        }

        log.info("Using DefaultAzureCredential for Azure authentication");
        return new DefaultAzureCredentialBuilder().build();
    }
}
