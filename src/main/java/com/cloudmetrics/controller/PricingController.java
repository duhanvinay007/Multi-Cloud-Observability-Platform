package com.cloudmetrics.controller;

import com.cloudmetrics.domain.pricing.RegionPricingResponse;
import com.cloudmetrics.service.AwsPricingService;
import com.cloudmetrics.service.AzureRetailPricingService;
import com.cloudmetrics.service.GcpCatalogPricingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/metrics/pricing")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class PricingController {

    private final GcpCatalogPricingService gcpCatalogPricingService;
    private final AzureRetailPricingService azureRetailPricingService;
    private final AwsPricingService awsPricingService;

    @GetMapping("/gcp")
    public ResponseEntity<RegionPricingResponse> getGcpPricing() {
        return ResponseEntity.ok(gcpCatalogPricingService.getPricing());
    }

    @GetMapping("/azure")
    public ResponseEntity<RegionPricingResponse> getAzurePricing() {
        return ResponseEntity.ok(azureRetailPricingService.getPricing());
    }

    @GetMapping("/aws")
    public ResponseEntity<RegionPricingResponse> getAwsPricing() {
        return ResponseEntity.ok(awsPricingService.getPricing());
    }
}
