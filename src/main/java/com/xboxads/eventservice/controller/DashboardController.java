package com.xboxads.eventservice.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * ── Dashboard Controller ─────────────────────────────────────────
 *
 * Serves the monitoring dashboard.
 * The dashboard is a static HTML/CSS/JS page that polls the metrics API.
 *
 * WHY A SERVER-RENDERED PAGE (not a separate React app)?
 *   For a monitoring dashboard, simplicity wins. No build step, no npm,
 *   no bundler  - just open the browser and see metrics. In production,
 *   you'd use Grafana for monitoring, but this demonstrates the concept.
 */
@Controller
public class DashboardController {

    @GetMapping("/")
    public String dashboard() {
        return "forward:/index.html";
    }
}
