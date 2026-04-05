-- ═══════════════════════════════════════════════════════════════════
--  BigQuery Table Definition  - Ad Events
--
--  WHY PARTITIONING + CLUSTERING?
--
--    Without partitioning, a query like "last 24 hours of events"
--    scans the ENTIRE table (billions of rows, $$$ in scan costs).
--
--    With PARTITION BY event_timestamp:
--      → BigQuery stores data in daily partitions
--      → "WHERE event_timestamp >= TIMESTAMP_SUB(..., INTERVAL 1 DAY)"
--        only reads 1 partition instead of all history
--      → 100x less data scanned = 100x cheaper + faster
--
--    With CLUSTER BY publisher_id:
--      → Within each partition, data is sorted by publisher_id
--      → "GROUP BY publisher_id" queries skip irrelevant blocks
--      → CTR-by-publisher queries: ~30s → <3s
-- ═══════════════════════════════════════════════════════════════════

CREATE TABLE IF NOT EXISTS `ad-events-demo.ad_events.raw_events`
(
    event_id            STRING      NOT NULL,
    event_type          STRING      NOT NULL,   -- 'IMPRESSION' or 'CLICK'
    publisher_id        STRING      NOT NULL,
    ad_unit_id          STRING      NOT NULL,
    session_id          STRING      NOT NULL,
    event_timestamp     TIMESTAMP   NOT NULL,
    ingestion_timestamp TIMESTAMP   NOT NULL
)
PARTITION BY DATE(event_timestamp)       -- ← Daily partitions
CLUSTER BY publisher_id                  -- ← Sorted within partitions
OPTIONS (
    description = 'Raw ad impression and click events for the ad events platform',
    require_partition_filter = true       -- ← Force users to filter by date (prevents full scans)
);

-- ═══════════════════════════════════════════════════════════════════
--  Example Queries (run these in BigQuery console)
-- ═══════════════════════════════════════════════════════════════════

-- 1. CTR by publisher (last 24 hours)
-- Expected: <3 seconds across millions of rows
SELECT
    publisher_id,
    COUNTIF(event_type = 'IMPRESSION') AS impressions,
    COUNTIF(event_type = 'CLICK') AS clicks,
    SAFE_DIVIDE(
        COUNTIF(event_type = 'CLICK'),
        COUNTIF(event_type = 'IMPRESSION')
    ) * 100 AS ctr_percent
FROM `ad-events-demo.ad_events.raw_events`
WHERE event_timestamp >= TIMESTAMP_SUB(CURRENT_TIMESTAMP(), INTERVAL 24 HOUR)
GROUP BY publisher_id
ORDER BY ctr_percent DESC;

-- 2. Hourly event volume (spot traffic patterns)
SELECT
    TIMESTAMP_TRUNC(event_timestamp, HOUR) AS hour,
    event_type,
    COUNT(*) AS event_count
FROM `ad-events-demo.ad_events.raw_events`
WHERE event_timestamp >= TIMESTAMP_SUB(CURRENT_TIMESTAMP(), INTERVAL 7 DAY)
GROUP BY hour, event_type
ORDER BY hour DESC;

-- 3. Top ad units by engagement
SELECT
    ad_unit_id,
    COUNTIF(event_type = 'CLICK') AS clicks,
    COUNTIF(event_type = 'IMPRESSION') AS impressions,
    SAFE_DIVIDE(COUNTIF(event_type = 'CLICK'), COUNTIF(event_type = 'IMPRESSION')) * 100 AS ctr
FROM `ad-events-demo.ad_events.raw_events`
WHERE event_timestamp >= TIMESTAMP_SUB(CURRENT_TIMESTAMP(), INTERVAL 24 HOUR)
GROUP BY ad_unit_id
ORDER BY ctr DESC;
