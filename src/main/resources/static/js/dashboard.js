/**
 * ═══════════════════════════════════════════════════════════════
 *  Ad Events Service  - Dashboard Controller
 *
 *  Runs in TWO modes:
 *    1. LIVE MODE  → polls the Spring Boot backend API
 *    2. DEMO MODE  → simulates everything client-side (for Vercel deploy)
 *
 *  Also manages:
 *    - Interactive guided tour (step-by-step walkthrough)
 *    - Info tooltip bubbles on metric cards
 *    - Contextual toast notifications
 *    - Scroll-triggered animations on design cards
 * ═══════════════════════════════════════════════════════════════
 */

// ── State ───────────────────────────────────────────────────

let demoMode = false;          // true = client-side simulation (no backend)
let simulationRunning = false;
let simulationInterval = null;
let metricsInterval = null;
let startTime = Date.now();
let openTooltip = null;        // currently open tooltip id

// Demo mode counters
const demo = {
    impressions: 0,
    clicks: 0,
    byPublisher: {},
    eventsInWindow: 0,
    publishers: ['pub-minecraft', 'pub-halo', 'pub-forza', 'pub-starfield',
                 'pub-seaofthieves', 'pub-grounded', 'pub-fable'],
};

// ── Tab Navigation ──────────────────────────────────────────

document.querySelectorAll('.nav-tab').forEach(tab => {
    tab.addEventListener('click', () => {
        document.querySelectorAll('.nav-tab').forEach(t => t.classList.remove('active'));
        document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));
        tab.classList.add('active');
        document.getElementById('tab-' + tab.dataset.tab).classList.add('active');
        triggerScrollAnimations();
    });
});

// ── Tooltip System ──────────────────────────────────────────

document.querySelectorAll('.info-icon').forEach(icon => {
    icon.addEventListener('click', (e) => {
        e.stopPropagation();
        const tipId = 'tip-' + icon.dataset.tooltip;
        const tip = document.getElementById(tipId);
        if (!tip) return;

        // Close any open tooltip
        if (openTooltip && openTooltip !== tipId) {
            document.getElementById(openTooltip)?.classList.remove('visible');
        }

        tip.classList.toggle('visible');
        openTooltip = tip.classList.contains('visible') ? tipId : null;
    });
});

// Close tooltips when clicking elsewhere
document.addEventListener('click', () => {
    if (openTooltip) {
        document.getElementById(openTooltip)?.classList.remove('visible');
        openTooltip = null;
    }
});

// ── Scroll Animations (design cards fade in) ────────────────

function triggerScrollAnimations() {
    document.querySelectorAll('.design-card').forEach(card => {
        const rect = card.getBoundingClientRect();
        if (rect.top < window.innerHeight - 60) {
            card.classList.add('visible');
        }
    });
}

window.addEventListener('scroll', triggerScrollAnimations);
window.addEventListener('load', () => {
    // Small delay so initial cards animate in
    setTimeout(triggerScrollAnimations, 200);
});

// ── Toast Notifications ─────────────────────────────────────

function showToast(title, body) {
    const container = document.getElementById('toastContainer');
    const toast = document.createElement('div');
    toast.className = 'toast';
    toast.innerHTML = `<div class="toast-title">${title}</div><div class="toast-body">${body}</div>`;
    container.appendChild(toast);

    // Auto-remove after animation completes
    setTimeout(() => toast.remove(), 5500);
}

// ── Welcome Modal ───────────────────────────────────────────

function dismissWelcome(startTourAfter) {
    document.getElementById('welcomeOverlay').classList.add('hidden');
    if (startTourAfter) {
        setTimeout(startTour, 400);
    }
}

// ── Guided Tour ─────────────────────────────────────────────

const tourSteps = [
    {
        target: '#simulatorPanel',
        title: 'Event Simulator',
        text: 'This is your control panel. Click <strong>"Start Simulation"</strong> to generate fake ad events. The system will begin ingesting impression and click events at the rate you set  - just like a real ad platform receiving traffic from games.',
    },
    {
        target: '#metricsGrid',
        title: 'Real-Time Metrics',
        text: 'These cards update every 2 seconds with live data. <strong>Hover the (i) icons</strong> on each card to learn what that metric means and why it matters. This is exactly what an on-call engineer monitors during a live campaign.',
    },
    {
        target: '#publisherTable',
        title: 'Publisher Performance Table',
        text: 'Each row is a different game publisher. In a real ad platform, this shows which games have the most engaged ad experiences. The <strong>CTR (Click-Through Rate)</strong> is the core health metric  - clicks divided by impressions.',
    },
    {
        target: '#navTabs',
        title: 'Explore the Tabs',
        text: '<strong>Architecture & Design</strong> walks through every technology choice with annotated "why" explanations. <strong>API Reference</strong> documents the backend endpoints. <strong>Source Code</strong> shows the full project structure and example queries.',
    },
    {
        target: '#logStream',
        title: 'Live Event Stream',
        text: 'A real-time feed of events flowing through the system. In production, this would stream to a centralized logging service like ELK Stack or Datadog for debugging and auditing.',
    },
];

let tourIndex = -1;

function startTour() {
    tourIndex = 0;
    showTourStep();
}

function showTourStep() {
    if (tourIndex < 0 || tourIndex >= tourSteps.length) {
        endTour();
        return;
    }

    const step = tourSteps[tourIndex];
    const target = document.querySelector(step.target);
    if (!target) { tourIndex++; showTourStep(); return; }

    // Make sure we're on the dashboard tab
    if (tourIndex < tourSteps.length) {
        document.querySelectorAll('.nav-tab').forEach(t => t.classList.remove('active'));
        document.querySelectorAll('.tab-content').forEach(c => c.classList.remove('active'));
        document.querySelector('[data-tab="dashboard"]').classList.add('active');
        document.getElementById('tab-dashboard').classList.add('active');
    }

    // Scroll target into view
    target.scrollIntoView({ behavior: 'smooth', block: 'center' });

    // Show overlay
    document.getElementById('tourOverlay').classList.add('active');

    // Highlight target
    document.querySelectorAll('.tour-highlight').forEach(el => el.classList.remove('tour-highlight'));
    target.classList.add('tour-highlight');

    // Build popup
    const popup = document.getElementById('tourPopup');
    const dots = tourSteps.map((_, i) =>
        `<div class="tour-dot ${i === tourIndex ? 'active' : ''}"></div>`
    ).join('');

    const isLast = tourIndex === tourSteps.length - 1;

    popup.innerHTML = `
        <div class="tour-step-label">Step ${tourIndex + 1} of ${tourSteps.length}</div>
        <h3>${step.title}</h3>
        <p>${step.text}</p>
        <div class="tour-buttons">
            <button class="tour-btn tour-btn-skip" onclick="endTour()">Skip tour</button>
            <div class="tour-dots">${dots}</div>
            <button class="tour-btn tour-btn-next" onclick="nextTourStep()">
                ${isLast ? 'Finish' : 'Next'}
            </button>
        </div>
    `;

    // Position popup near the target, clamped to viewport
    popup.style.display = 'block';

    // Wait for scroll to finish, then position relative to viewport
    setTimeout(() => {
        const rect = target.getBoundingClientRect();
        const popupHeight = popup.offsetHeight || 260;
        const popupWidth = popup.offsetWidth || 380;

        // Vertical: prefer below target, fall back to above, clamp to viewport
        let top;
        const spaceBelow = window.innerHeight - rect.bottom;
        if (spaceBelow > popupHeight + 20) {
            top = rect.bottom + 16;
        } else if (rect.top > popupHeight + 20) {
            top = rect.top - popupHeight - 16;
        } else {
            // Not enough room above or below, center in viewport
            top = Math.max(20, (window.innerHeight - popupHeight) / 2);
        }
        // Clamp so it never goes off the bottom
        top = Math.min(top, window.innerHeight - popupHeight - 20);
        top = Math.max(20, top);

        // Horizontal: clamp to viewport
        let left = Math.max(20, Math.min(rect.left, window.innerWidth - popupWidth - 20));

        popup.style.top = top + 'px';
        popup.style.left = left + 'px';
        popup.style.position = 'fixed';
    }, 450);
}

function nextTourStep() {
    tourIndex++;
    showTourStep();
}

function endTour() {
    tourIndex = -1;
    document.getElementById('tourOverlay').classList.remove('active');
    document.getElementById('tourPopup').style.display = 'none';
    document.querySelectorAll('.tour-highlight').forEach(el => el.classList.remove('tour-highlight'));
    showToast('Tour Complete', 'Try clicking "Start Simulation" to see the dashboard in action!');
}

// ── Backend Detection ───────────────────────────────────────

async function detectBackend() {
    try {
        const res = await fetch('/api/v1/events/health', { signal: AbortSignal.timeout(2000) });
        if (res.ok) {
            demoMode = false;
            setServiceStatus(true, 'Backend Connected');
            addLogEntry('INFO', 'Connected to Spring Boot backend.');
            return;
        }
    } catch (e) { /* expected when no backend */ }

    demoMode = true;
    setServiceStatus(true, 'Demo Mode');
    addLogEntry('INFO', 'Running in demo mode (client-side simulation). No backend required.');
}

// ── Metrics Polling / Demo Updates ──────────────────────────

function startMetricsPolling() {
    updateDashboardFromDemo();
    metricsInterval = setInterval(() => {
        if (demoMode) {
            updateDashboardFromDemo();
        } else {
            fetchMetricsFromBackend();
        }
    }, 2000);
}

async function fetchMetricsFromBackend() {
    try {
        const res = await fetch('/api/v1/metrics');
        if (!res.ok) throw new Error('HTTP ' + res.status);
        const data = await res.json();
        updateDashboard(data);
        setServiceStatus(true, 'Backend Connected');
    } catch (e) {
        // Backend went down, switch to demo
        demoMode = true;
        setServiceStatus(true, 'Demo Mode');
    }
}

function updateDashboardFromDemo() {
    const uptimeSec = Math.floor((Date.now() - startTime) / 1000);
    const total = demo.impressions + demo.clicks;
    const ctr = demo.impressions > 0 ? (demo.clicks / demo.impressions) * 100 : 0;
    const eps = demo.eventsInWindow / 5;
    demo.eventsInWindow = 0;

    // Simulate realistic p95 latency when running
    const p95 = simulationRunning ? (1 + Math.random() * 4) : 0;

    const ctrByPub = {};
    for (const pub of Object.keys(demo.byPublisher)) {
        const d = demo.byPublisher[pub];
        ctrByPub[pub] = d.impressions > 0 ? Math.round((d.clicks / d.impressions) * 10000) / 100 : 0;
    }

    updateDashboard({
        totalImpressions: demo.impressions,
        totalClicks: demo.clicks,
        overallCtr: Math.round(ctr * 100) / 100,
        ctrByPublisher: ctrByPub,
        eventsPerSecond: Math.round(eps * 10) / 10,
        p95LatencyMs: Math.round(p95 * 100) / 100,
        uptimeSeconds: uptimeSec,
        totalEventsProcessed: total,
    });
}

function updateDashboard(m) {
    document.getElementById('totalImpressions').textContent = m.totalImpressions.toLocaleString();
    document.getElementById('totalClicks').textContent = m.totalClicks.toLocaleString();

    const ctrEl = document.getElementById('overallCtr');
    ctrEl.textContent = m.overallCtr.toFixed(2) + '%';
    ctrEl.className = 'metric-value ' + getCtrClass(m.overallCtr);

    document.getElementById('eventsPerSecond').textContent = m.eventsPerSecond.toFixed(1);

    const p95El = document.getElementById('p95Latency');
    p95El.textContent = m.p95LatencyMs.toFixed(2) + ' ms';
    p95El.className = 'metric-value ' + getLatencyClass(m.p95LatencyMs);

    document.getElementById('uptime').textContent = formatUptime(m.uptimeSeconds);

    updatePublisherTable(m.ctrByPublisher);
}

function getCtrClass(ctr) {
    if (ctr === 0) return '';
    if (ctr > 10) return 'warning';
    if (ctr > 2) return 'green';
    return 'info';
}

function getLatencyClass(lat) {
    if (lat === 0) return '';
    if (lat > 50) return 'danger';
    if (lat > 20) return 'warning';
    return 'green';
}

function formatUptime(s) {
    if (s < 60) return s + 's';
    if (s < 3600) return Math.floor(s / 60) + 'm ' + (s % 60) + 's';
    return Math.floor(s / 3600) + 'h ' + Math.floor((s % 3600) / 60) + 'm';
}

// ── Publisher Table ─────────────────────────────────────────

function updatePublisherTable(ctrByPub) {
    const tbody = document.getElementById('publisherTableBody');
    const pubs = Object.entries(ctrByPub);

    if (!pubs.length) {
        tbody.innerHTML = '<tr><td colspan="3" style="color:var(--text-muted);text-align:center;padding:40px;">No data yet  - start the simulator</td></tr>';
        return;
    }

    pubs.sort((a, b) => b[1] - a[1]);
    tbody.innerHTML = pubs.map(([pub, ctr]) => {
        const bar = Math.min(ctr * 5, 100);
        const name = pub.replace('pub-', '');
        const display = name.charAt(0).toUpperCase() + name.slice(1);
        return `<tr><td>${pub}</td><td>${ctr.toFixed(2)}%</td><td><span class="ctr-bar" style="width:${bar}px;"></span>${display}</td></tr>`;
    }).join('');
}

// ── Service Status ──────────────────────────────────────────

function setServiceStatus(online, label) {
    const dot = document.getElementById('statusDot');
    const text = document.getElementById('statusText');
    if (online) {
        dot.classList.remove('offline');
        text.textContent = label || 'Online';
    } else {
        dot.classList.add('offline');
        text.textContent = 'Offline';
    }
}

// ── Simulator ───────────────────────────────────────────────

function startSimulation() {
    const rate = parseInt(document.getElementById('eventsPerSec').value) || 200;

    if (demoMode) {
        // Client-side simulation
        simulationRunning = true;
        document.getElementById('btnStart').disabled = true;
        document.getElementById('btnStop').disabled = false;

        const intervalMs = Math.max(1, Math.floor(1000 / rate));
        const batchSize = Math.max(1, Math.floor(rate / (1000 / intervalMs)));

        simulationInterval = setInterval(() => {
            for (let i = 0; i < batchSize; i++) generateDemoEvent();
        }, intervalMs);

        addLogEntry('INFO', `Demo simulation started at ~${rate} events/sec`);
        showToast('Simulation Started',
            `Generating ~${rate} events/sec. Watch the metric cards above update every 2 seconds. ` +
            `Impressions and clicks are counted separately, and CTR (click-through rate) is computed in real-time.`
        );
    } else {
        // Backend simulation
        fetch(`/api/v1/simulator/start?eventsPerSecond=${rate}`, { method: 'POST' })
            .then(r => r.json())
            .then(d => {
                simulationRunning = true;
                document.getElementById('btnStart').disabled = true;
                document.getElementById('btnStop').disabled = false;
                addLogEntry('INFO', `Backend simulation started at ${rate} events/sec`);
                showToast('Simulation Started', `The Spring Boot backend is now generating ${rate} events/sec.`);
            })
            .catch(e => addLogEntry('ERROR', 'Failed to start: ' + e.message));
    }
}

function stopSimulation() {
    simulationRunning = false;
    document.getElementById('btnStart').disabled = false;
    document.getElementById('btnStop').disabled = true;

    if (demoMode) {
        clearInterval(simulationInterval);
        addLogEntry('INFO', 'Demo simulation stopped');
        showToast('Simulation Stopped', 'Event generation paused. The metrics show the final totals.');
    } else {
        fetch('/api/v1/simulator/stop', { method: 'POST' }).catch(() => {});
        addLogEntry('INFO', 'Backend simulation stopped');
    }
}

function sendSingleEvent() {
    if (demoMode) {
        generateDemoEvent();
        const type = Math.random() < 0.7 ? 'IMPRESSION' : 'CLICK';
        addLogEntry('INFO', `Sent single ${type} event (demo mode)`);
        showToast('Event Sent',
            `A single ${type} event was generated. In the real backend, this hits POST /api/v1/events ` +
            `and returns HTTP 202 Accepted  - the event is queued for async processing.`
        );
    } else {
        const evt = {
            eventId: 'evt-manual-' + Date.now(),
            eventType: Math.random() < 0.7 ? 'IMPRESSION' : 'CLICK',
            publisherId: 'pub-halo',
            adUnitId: 'ad-banner-top',
            sessionId: 'session-' + Math.random().toString(36).substr(2, 6),
            timestamp: Date.now(),
        };
        fetch('/api/v1/events', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify(evt),
        })
            .then(r => r.json())
            .then(d => addLogEntry('INFO', `Sent ${evt.eventType} → ${d.status}`))
            .catch(e => addLogEntry('ERROR', e.message));
    }
}

function generateDemoEvent() {
    const pub = demo.publishers[Math.floor(Math.random() * demo.publishers.length)];
    const isClick = Math.random() < 0.15;

    if (!demo.byPublisher[pub]) {
        demo.byPublisher[pub] = { impressions: 0, clicks: 0 };
    }

    if (isClick) {
        demo.clicks++;
        demo.byPublisher[pub].clicks++;
    } else {
        demo.impressions++;
        demo.byPublisher[pub].impressions++;
    }

    demo.eventsInWindow++;
}

// ── Log Stream ──────────────────────────────────────────────

function addLogEntry(level, message) {
    const log = document.getElementById('logStream');
    const ts = new Date().toTimeString().split(' ')[0];
    const entry = document.createElement('div');
    entry.className = 'log-entry';
    entry.innerHTML = `<span class="timestamp">[${ts}]</span> <span class="level-${level.toLowerCase()}">${level}</span> <span class="message">${message}</span>`;
    log.appendChild(entry);
    log.scrollTop = log.scrollHeight;
    while (log.children.length > 100) log.removeChild(log.firstChild);
}

// ── AI Chatbot (Groq) ───────────────────────────────────────

// API key is loaded from config.js (gitignored) or can be set via ?groq_key= URL param
let GROQ_API_KEY = window.GROQ_API_KEY || new URLSearchParams(window.location.search).get('groq_key') || '';
const GROQ_MODEL = 'llama-3.1-8b-instant';

const CHAT_SYSTEM_PROMPT = `You are an AI assistant embedded in Jacob Kadari's "High Throughput Ad Events Service" project. Your job is to answer questions about the project clearly and concisely. Respond in 2-4 sentences unless more detail is needed. Do not use em dashes. Use plain, conversational language.

Here is everything you need to know about this project:

PROJECT OVERVIEW:
This is a simulated Publisher Ads & Monetization platform backend built in Java. It ingests ad impression and click events at high throughput, aggregates them in real-time, and exports metrics to Google BigQuery for analysis. It models the same patterns used in production ad-serving systems that handle billions of requests per day.

TECH STACK:
- Java 17 + Spring Boot 3.2 (backend framework)
- Google BigQuery (serverless analytics, partitioned by event_timestamp, clustered by publisher_id)
- Docker (multi-stage build, slim runtime image ~200MB)
- Kubernetes (Deployment, Service, HPA that auto-scales 2-10 pods based on CPU)
- JMeter (step load test: 50 -> 500 -> 5000 concurrent users)
- Micrometer + Prometheus (metrics, p50/p95/p99 latency histograms)
- Jenkins (CI/CD pipeline: build -> test -> load test -> Docker -> deploy)
- Gradle (build tool)

ARCHITECTURE FLOW:
1. Ad client sends POST /api/v1/events with an event (impression or click)
2. BackpressureFilter checks concurrent requests. If over 5000, returns HTTP 429.
3. EventController accepts the event and returns HTTP 202 Accepted immediately (async).
4. EventIngestionService adds event to a ConcurrentLinkedQueue (lock-free) and hands off to an async thread pool (8 core, 32 max threads).
5. EventAggregationService updates in-memory counters using LongAdder (per-publisher) and AtomicLong (global). This is the hot path.
6. Every 30 seconds, BigQueryExportService drains the buffer and batch-inserts events into BigQuery (10K per batch to minimize API costs).
7. ThroughputMonitorService computes events/sec and p95 latency every 5 seconds.
8. The dashboard polls GET /api/v1/metrics every 2 seconds to update the UI.

KEY DESIGN DECISIONS:
- ConcurrentLinkedQueue instead of ArrayBlockingQueue: lock-free, scales linearly under contention
- LongAdder instead of AtomicLong for per-publisher counters: ~4x faster under 32 concurrent writers
- CallerRunsPolicy for thread pool rejection: never drops events, gracefully degrades instead
- HTTP 202 Accepted: non-blocking, the client doesn't wait for processing
- Batch export to BigQuery (not per-event): reduces API calls by 10,000x, keeps costs predictable
- BigQuery partitioning + clustering: CTR queries across millions of rows run in under 3 seconds
- Jackson streaming API: reduces memory overhead vs standard ObjectMapper, brought p95 latency down ~40%

API ENDPOINTS:
- POST /api/v1/events - ingest single event (returns 202)
- POST /api/v1/events/batch - ingest batch of events
- GET /api/v1/events/health - health check (K8s liveness probe)
- GET /api/v1/metrics - full metrics snapshot (dashboard uses this)
- GET /api/v1/metrics/ctr - CTR summary
- GET /actuator/prometheus - Prometheus metrics export
- POST /api/v1/simulator/start?eventsPerSecond=N - start demo event generator
- POST /api/v1/simulator/stop - stop demo event generator

METRICS EXPLAINED:
- Total Impressions: number of ads shown to users
- Total Clicks: number of user interactions with ads
- CTR (Click-Through Rate): clicks / impressions. Industry benchmark is 0.5-2%. If it spikes above 10%, could be click fraud. If it's 0%, ads aren't rendering.
- Events/sec: current throughput, used for capacity planning
- p95 Latency: 95th percentile processing time. If over 50ms, users see blank ad tiles.

KUBERNETES SCALING:
- 2 pods minimum (always on), up to 10 pods max
- HPA triggers scale-up at 70% CPU
- Each pod handles ~5K events/sec
- 10 pods = 50K events/sec = ~4.3 billion events/day

ABOUT JACOB:
Jacob Kadari built this as a personal project to practice high-throughput backend engineering patterns used in ad-serving systems.`;

let chatHistory = [];

function toggleChat() {
    const panel = document.getElementById('chatPanel');
    const fab = document.getElementById('chatFabIcon');
    const isOpen = panel.classList.toggle('open');
    fab.textContent = isOpen ? '\u2715' : '?';
    if (isOpen) {
        document.getElementById('chatInput').focus();
    }
}

async function sendChatMessage() {
    const input = document.getElementById('chatInput');
    const text = input.value.trim();
    if (!text) return;

    input.value = '';
    appendChatMessage('user', text);

    if (!GROQ_API_KEY) {
        appendChatMessage('ai', 'The AI chatbot needs an API key to work. Add ?groq_key=YOUR_KEY to the URL, or create a js/config.js file with: window.GROQ_API_KEY = "your-key-here"');
        return;
    }

    chatHistory.push({ role: 'user', content: text });

    // Show typing indicator
    const typingEl = appendTypingIndicator();

    try {
        const res = await fetch('https://api.groq.com/openai/v1/chat/completions', {
            method: 'POST',
            headers: {
                'Content-Type': 'application/json',
                'Authorization': 'Bearer ' + GROQ_API_KEY,
            },
            body: JSON.stringify({
                model: GROQ_MODEL,
                messages: [
                    { role: 'system', content: CHAT_SYSTEM_PROMPT },
                    ...chatHistory.slice(-10), // keep last 10 messages for context
                ],
                max_tokens: 400,
                temperature: 0.5,
            }),
        });

        typingEl.remove();

        if (!res.ok) {
            const err = await res.text();
            appendChatMessage('ai', 'Sorry, something went wrong. Please try again.');
            console.error('Groq API error:', err);
            return;
        }

        const data = await res.json();
        const reply = data.choices[0].message.content;
        chatHistory.push({ role: 'assistant', content: reply });
        appendChatMessage('ai', reply);

    } catch (e) {
        typingEl.remove();
        appendChatMessage('ai', 'Could not reach the AI service. Check your connection and try again.');
        console.error('Chat error:', e);
    }
}

function appendChatMessage(role, text) {
    const container = document.getElementById('chatMessages');
    const msg = document.createElement('div');
    msg.className = 'chat-msg chat-msg-' + (role === 'user' ? 'user' : 'ai');
    msg.innerHTML = `<div class="chat-msg-bubble">${escapeHtml(text)}</div>`;
    container.appendChild(msg);
    container.scrollTop = container.scrollHeight;
    return msg;
}

function appendTypingIndicator() {
    const container = document.getElementById('chatMessages');
    const msg = document.createElement('div');
    msg.className = 'chat-msg chat-msg-ai';
    msg.innerHTML = '<div class="chat-typing"><span></span><span></span><span></span></div>';
    container.appendChild(msg);
    container.scrollTop = container.scrollHeight;
    return msg;
}

function escapeHtml(str) {
    const div = document.createElement('div');
    div.textContent = str;
    return div.innerHTML;
}

// ── Initialize ──────────────────────────────────────────────

document.addEventListener('DOMContentLoaded', async () => {
    await detectBackend();
    startMetricsPolling();
    triggerScrollAnimations();
    addLogEntry('INFO', 'Dashboard ready. ' + (demoMode ? 'Running in demo mode.' : 'Connected to backend.'));
});
