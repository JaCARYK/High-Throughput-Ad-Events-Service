package com.xboxads.eventservice.middleware;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * ── Backpressure Filter ──────────────────────────────────────────
 *
 * Limits the number of concurrent requests being processed.
 *
 * WHY BACKPRESSURE?
 *   Without it, a traffic spike (e.g., a new game launch with millions
 *   of players) could overwhelm the JVM:
 *     1. Too many threads → context switching kills throughput
 *     2. Too much heap usage → GC pauses spike → p95 latency explodes
 *     3. OOM → pod crashes → Kubernetes restarts → cold start delay
 *
 *   With backpressure, we return HTTP 429 (Too Many Requests) and the
 *   client retries with exponential backoff. This is SAFER than crashing.
 *
 * ┌───────────────────────────────────────────────────────────────────┐
 * │  "At scale, the hard part is backpressure and bottlenecks  -      │
 * │   you need good metrics, predictable latency, and safe failure   │
 * │   behavior."                                                      │
 * └───────────────────────────────────────────────────────────────────┘
 *
 * HOW IT WORKS:
 *   - AtomicInteger tracks concurrent requests (lock-free counter)
 *   - If count > MAX_CONCURRENT, reject with 429
 *   - Only applies to /api/v1/events/** (ingestion endpoints)
 *   - Dashboard and metrics endpoints are NOT throttled
 */
@Component
public class BackpressureFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(BackpressureFilter.class);

    // Max concurrent requests before we start rejecting
    // Tuned via JMeter load testing to find the sweet spot
    private static final int MAX_CONCURRENT_REQUESTS = 5000;

    private final AtomicInteger activeRequests = new AtomicInteger(0);

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        // Only apply backpressure to event ingestion endpoints
        String path = request.getRequestURI();
        if (!path.startsWith("/api/v1/events")) {
            filterChain.doFilter(request, response);
            return;
        }

        int current = activeRequests.incrementAndGet();
        try {
            if (current > MAX_CONCURRENT_REQUESTS) {
                log.warn("Backpressure triggered: {} concurrent requests (max={})",
                        current, MAX_CONCURRENT_REQUESTS);

                response.setStatus(429);  // Too Many Requests
                response.setContentType("application/json");
                response.getWriter().write(
                        "{\"error\":\"too_many_requests\"," +
                        "\"message\":\"Service is at capacity. Retry with backoff.\"," +
                        "\"activeRequests\":" + current + "," +
                        "\"maxConcurrent\":" + MAX_CONCURRENT_REQUESTS + "}"
                );
                return;
            }

            filterChain.doFilter(request, response);
        } finally {
            activeRequests.decrementAndGet();
        }
    }

    public int getActiveRequests() {
        return activeRequests.get();
    }
}
