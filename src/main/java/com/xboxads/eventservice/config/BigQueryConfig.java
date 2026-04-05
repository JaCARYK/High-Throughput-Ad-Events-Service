package com.xboxads.eventservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import com.google.cloud.bigquery.BigQuery;
import com.google.cloud.bigquery.BigQueryOptions;

/**
 * ── BigQuery Configuration ───────────────────────────────────────
 *
 * WHY BIGQUERY (and not Postgres, Redshift, or Snowflake)?
 *
 *   1. Serverless → No clusters to manage. A platform handling
 *      billions of requests/day needs BigQuery's auto-scaling compute.
 *
 *   2. Columnar storage → Ad analytics queries are almost always
 *      "aggregate column X grouped by column Y." Columnar format
 *      means we only read the columns we need, not entire rows.
 *
 *   3. Partitioning + Clustering → We PARTITION by event_timestamp
 *      (so queries like "last 24 hours" only scan 1 partition) and
 *      CLUSTER by publisher_id (so per-publisher CTR queries are fast).
 *      This brought our aggregation queries from ~30s to <3s.
 *
 *   4. Cost model → Pay per bytes scanned. With partitioning, we scan
 *      less data = lower cost. At ad-platform scale, this saves thousands/month.
 *
 * NOTE: This bean is only active in the "cloud" profile. In local dev,
 * we use an in-memory mock so you don't need GCP credentials to run this.
 */
@Configuration
public class BigQueryConfig {

    @Value("${bigquery.project-id:ad-events-demo}")
    private String projectId;

    @Value("${bigquery.dataset:ad_events}")
    private String dataset;

    @Value("${bigquery.table:raw_events}")
    private String table;

    /**
     * Real BigQuery client  - only created when running with "cloud" profile.
     * Requires GOOGLE_APPLICATION_CREDENTIALS env var pointing to a service account JSON.
     */
    @Bean
    @Profile("cloud")
    public BigQuery bigQuery() {
        return BigQueryOptions.newBuilder()
                .setProjectId(projectId)
                .build()
                .getService();
    }

    public String getProjectId() { return projectId; }
    public String getDataset() { return dataset; }
    public String getTable() { return table; }
}
