package com.cloudmetrics.service.impl;

import com.cloudmetrics.config.properties.GcpProperties;
import com.cloudmetrics.domain.cost.CostBreakdownItem;
import com.cloudmetrics.domain.cost.CostSummary;
import com.cloudmetrics.domain.cost.CostTimeSeriesPoint;
import com.cloudmetrics.service.CostService;
import com.google.cloud.bigquery.BigQuery;
import com.google.cloud.bigquery.FieldValueList;
import com.google.cloud.bigquery.Job;
import com.google.cloud.bigquery.JobId;
import com.google.cloud.bigquery.JobInfo;
import com.google.cloud.bigquery.QueryJobConfiguration;
import com.google.cloud.bigquery.QueryParameterValue;
import com.google.cloud.bigquery.TableResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnBean(BigQuery.class)
public class GcpCostService implements CostService {

    private final BigQuery bigQuery;
    private final GcpProperties gcpProperties;

    @Override
    public String getCloud() {
        return "gcp";
    }

    @Override
    public CostSummary getCostSummary() {
        GcpProperties.Billing billing = gcpProperties.getBilling();

        if (billing == null || !billing.isEnabled()) {
            return CostSummary.builder()
                    .cloud("gcp")
                    .status("GCP billing disabled")
                    .build();
        }

        if (!StringUtils.hasText(billing.getDataset()) || !StringUtils.hasText(billing.getTable())) {
            return CostSummary.builder()
                    .cloud("gcp")
                    .status("Configure gcp.billing.dataset and gcp.billing.table to enable cost data")
                    .build();
        }

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate periodStart = today.withDayOfMonth(1);
        LocalDate periodEnd = today.plusDays(1);
        String location = billing.getLocation();

        try {
            String tableFqn = String.format("`%s.%s.%s`",
                    resolveBillingProjectId(),
                    billing.getDataset(),
                    billing.getTable());

            List<CostTimeSeriesPoint> daily = fetchDailyCosts(tableFqn, periodStart, periodEnd, location);
            List<CostBreakdownItem> topServices = fetchTopServices(tableFqn, periodStart, periodEnd, location);
            List<CostBreakdownItem> topProjects = fetchTopProjects(tableFqn, periodStart, periodEnd, location);

            double total = daily.stream().mapToDouble(CostTimeSeriesPoint::getAmount).sum();
            double dailyAverage = daily.isEmpty() ? 0 : total / daily.size();
            double forecast = dailyAverage * today.lengthOfMonth();
            String currency = daily.stream().findFirst().map(CostTimeSeriesPoint::getCurrency).orElse("USD");

            return CostSummary.builder()
                    .cloud("gcp")
                    .periodStart(periodStart)
                    .periodEnd(today)
                    .totalAmount(total)
                    .forecastAmount(forecast)
                    .dailyAverage(dailyAverage)
                    .currency(currency)
                    .dailyCosts(daily)
                    .topServices(topServices)
                    .topProjects(topProjects)
                    .status("ok")
                    .build();
        } catch (Exception ex) {
            log.error("Failed to fetch GCP cost data", ex);
            return CostSummary.builder()
                    .cloud("gcp")
                    .status("Failed to fetch GCP cost data: " + ex.getMessage())
                    .build();
        }
    }

    private List<CostTimeSeriesPoint> fetchDailyCosts(String tableFqn, LocalDate start, LocalDate end, String location) throws InterruptedException {
        String sql = """
                SELECT DATE(usage_start_time) AS usage_date,
                       SUM(cost) AS total_cost,
                       ANY_VALUE(currency) AS currency
                FROM %s
                WHERE DATE(usage_start_time) >= @startDate AND DATE(usage_start_time) < @endDate
                GROUP BY usage_date
                ORDER BY usage_date
                """.formatted(tableFqn);

        TableResult result = runQuery(sql, start, end, location);
        List<CostTimeSeriesPoint> points = new ArrayList<>();

        for (FieldValueList row : result.iterateAll()) {
            LocalDate date = LocalDate.parse(row.get("usage_date").getStringValue());
            double cost = row.get("total_cost").getDoubleValue();
            String currency = row.get("currency").isNull() ? "USD" : row.get("currency").getStringValue();
            points.add(CostTimeSeriesPoint.builder()
                    .date(date)
                    .amount(cost)
                    .currency(currency)
                    .build());
        }
        return points;
    }

    private List<CostBreakdownItem> fetchTopServices(String tableFqn, LocalDate start, LocalDate end, String location) throws InterruptedException {
        String sql = """
                SELECT service.description AS service,
                       SUM(cost) AS total_cost,
                       ANY_VALUE(currency) AS currency
                FROM %s
                WHERE DATE(usage_start_time) >= @startDate AND DATE(usage_start_time) < @endDate
                GROUP BY service
                ORDER BY total_cost DESC
                LIMIT 5
                """.formatted(tableFqn);

        TableResult result = runQuery(sql, start, end, location);
        List<CostBreakdownItem> services = new ArrayList<>();

        for (FieldValueList row : result.iterateAll()) {
            String service = row.get("service").isNull() ? "Unknown Service" : row.get("service").getStringValue();
            double cost = row.get("total_cost").getDoubleValue();
            String currency = row.get("currency").isNull() ? "USD" : row.get("currency").getStringValue();
            services.add(CostBreakdownItem.builder()
                    .name(service)
                    .amount(cost)
                    .currency(currency)
                    .build());
        }
        return services;
    }

    private List<CostBreakdownItem> fetchTopProjects(String tableFqn, LocalDate start, LocalDate end, String location) throws InterruptedException {
        String sql = """
                SELECT project.id AS project_id,
                       SUM(cost) AS total_cost,
                       ANY_VALUE(currency) AS currency
                FROM %s
                WHERE DATE(usage_start_time) >= @startDate AND DATE(usage_start_time) < @endDate
                GROUP BY project_id
                ORDER BY total_cost DESC
                LIMIT 5
                """.formatted(tableFqn);

        TableResult result = runQuery(sql, start, end, location);
        List<CostBreakdownItem> projects = new ArrayList<>();

        for (FieldValueList row : result.iterateAll()) {
            String projectId = row.get("project_id").isNull() ? "Unknown Project" : row.get("project_id").getStringValue();
            double cost = row.get("total_cost").getDoubleValue();
            String currency = row.get("currency").isNull() ? "USD" : row.get("currency").getStringValue();
            projects.add(CostBreakdownItem.builder()
                    .name(projectId)
                    .amount(cost)
                    .currency(currency)
                    .build());
        }

        projects.sort(Comparator.comparingDouble(CostBreakdownItem::getAmount).reversed());
        return projects;
    }

    private TableResult runQuery(String sql, LocalDate start, LocalDate end, String location) throws InterruptedException {
        QueryJobConfiguration queryConfig = QueryJobConfiguration.newBuilder(sql)
                .addNamedParameter("startDate", QueryParameterValue.date(start.toString()))
                .addNamedParameter("endDate", QueryParameterValue.date(end.toString()))
                .build();

        JobId jobId;
        if (StringUtils.hasText(location)) {
            jobId = JobId.newBuilder()
                    .setJob(UUID.randomUUID().toString())
                    .setLocation(location)
                    .build();
        } else {
            jobId = JobId.of(UUID.randomUUID().toString());
        }

        Job job = bigQuery.create(JobInfo.newBuilder(queryConfig).setJobId(jobId).build());
        job = job.waitFor();

        if (job == null) {
            throw new IllegalStateException("BigQuery job no longer exists");
        }

        if (job.getStatus().getError() != null) {
            throw new IllegalStateException("BigQuery job failed: " + job.getStatus().getError().toString());
        }

        return job.getQueryResults();
    }

    private String resolveBillingProjectId() {
        String billingProject = gcpProperties.getBilling().getBillingProjectId();
        if (StringUtils.hasText(billingProject)) {
            return billingProject;
        }
        return gcpProperties.getProjectId();
    }
}
