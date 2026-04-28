# Cloud Provider Onboarding

The backend is organized so controllers stay thin and provider business logic lives behind reusable services.

## Extension Points

1. Add the provider to `CloudProvider`.
2. Implement one or more `MetricsCollector<?>` beans for the provider.
3. Name collectors with the existing convention:
   - `<ProviderDisplayName>-Compute-Collector`
   - `<ProviderDisplayName>-Disk-Collector`
   - `<ProviderDisplayName>-Network-Collector`
   - `<ProviderDisplayName>-Database-Collector`
   - `<ProviderDisplayName>-StorageBucket-Collector`
   - `<ProviderDisplayName>-Cost-Collector`
4. Add provider-specific detail services only when the provider supports detailed inventory views.
5. Add or extend unit tests in `src/test/java/com/cloudmetrics/service`.

## Controller Rules

REST controllers should only handle HTTP concerns:

- request path mapping
- response shape
- status codes

Provider filtering, collector execution, failure isolation, and cost lookup belong in service classes such as `CloudMetricsQueryService` and `CostQueryService`.

## Failure Handling

One failing collector must not break the whole dashboard. `CloudMetricsQueryService` logs collector failures and returns metrics from the providers that are still available.
