import { DurableObject } from "cloudflare:workers";

const WINDOW_MS = 420_000;
const INTERVAL_SEC = 300;

export class PresenceShard extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    ctx.blockConcurrencyWhile(async () => {
      this.ctx.storage.sql.exec(
        "CREATE TABLE IF NOT EXISTS sessions (id TEXT PRIMARY KEY, expires_at INTEGER NOT NULL)"
      );
      this.ctx.storage.sql.exec(
        "CREATE INDEX IF NOT EXISTS idx_sessions_expires ON sessions(expires_at)"
      );
    });
  }

  async heartbeat(id, open) {
    const now = Date.now();
    this.ctx.storage.sql.exec("DELETE FROM sessions WHERE expires_at < ?", now);
    if (open) {
      this.ctx.storage.sql.exec(
        "INSERT OR REPLACE INTO sessions (id, expires_at) VALUES (?, ?)",
        id,
        now + WINDOW_MS
      );
    } else {
      this.ctx.storage.sql.exec("DELETE FROM sessions WHERE id = ?", id);
    }
    const row = this.ctx.storage.sql.exec(
      "SELECT COUNT(*) AS cnt FROM sessions WHERE expires_at >= ?",
      now
    ).one();
    return Number(row?.cnt ?? 0);
  }

  async getActiveCount() {
    const now = Date.now();
    this.ctx.storage.sql.exec("DELETE FROM sessions WHERE expires_at < ?", now);
    const row = this.ctx.storage.sql.exec(
      "SELECT COUNT(*) AS cnt FROM sessions WHERE expires_at >= ?",
      now
    ).one();
    return Number(row?.cnt ?? 0);
  }
}

async function readCounts(env) {
  const [android, pc] = await Promise.all([
    env.PRESENCE_SHARD.getByName("android").getActiveCount(),
    env.PRESENCE_SHARD.getByName("pc").getActiveCount(),
  ]);
  return { android, pc, total: android + pc };
}

function renderBadgeSvg(total) {
  const label = "LISTENING NOW";
  const value = total === 1 ? "1 ACTIVE" : `${total} ACTIVE`;
  const labelW = Math.round(label.length * 7.4 + 22);
  const valueW = Math.round(value.length * 7.6 + 24);
  const totalW = labelW + valueW;
  const accent = total > 0 ? "#10b981" : "#1f6feb";
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${totalW}" height="28" role="img" aria-label="${label}: ${value}">
  <title>${label}: ${value}</title>
  <g shape-rendering="crispEdges">
    <rect width="${labelW}" height="28" fill="#0d1117"/>
    <rect x="${labelW}" width="${valueW}" height="28" fill="${accent}"/>
  </g>
  <g fill="#fff" text-anchor="middle" font-family="Verdana,Geneva,DejaVu Sans,sans-serif" text-rendering="geometricPrecision" font-size="100">
    <text transform="scale(.1)" x="${(labelW / 2) * 10}" y="175" fill="#c9d1d9" font-weight="600" letter-spacing="0.5">${label}</text>
    <text transform="scale(.1)" x="${(labelW + valueW / 2) * 10}" y="175" fill="#ffffff" font-weight="bold">${value}</text>
  </g>
</svg>`;
}

function renderHtml(stats) {
  return `<!doctype html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width,initial-scale=1" />
  <title>VetroWave — Listening Now</title>
  <style>
    :root { color-scheme: dark; }
    * { box-sizing: border-box; }
    body {
      margin: 0; min-height: 100vh; display: grid; place-items: center; padding: 24px;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      background: radial-gradient(circle at 20% 20%, rgba(16,185,129,.22), transparent 45%),
                  radial-gradient(circle at 80% 75%, rgba(59,130,246,.22), transparent 45%), #090b10;
      color: #f3f4f6;
    }
    .card {
      width: 100%; max-width: 460px; padding: 28px; border-radius: 24px;
      background: rgba(24,26,34,.72); border: 1px solid rgba(255,255,255,.12);
      backdrop-filter: blur(24px); box-shadow: 0 24px 60px rgba(0,0,0,.45);
    }
    .pill {
      display: inline-flex; align-items: center; gap: 8px; padding: 6px 12px;
      border-radius: 999px; font-size: 12px; font-weight: 600;
      background: rgba(16,185,129,.14); color: #34d399; border: 1px solid rgba(16,185,129,.28);
    }
    .dot { width: 8px; height: 8px; border-radius: 50%; background: #10b981; box-shadow: 0 0 12px #10b981; }
    h1 { margin: 16px 0 4px; font-size: 48px; line-height: 1.05; letter-spacing: -0.03em; }
    .sub { color: #9ca3af; font-size: 14px; margin-bottom: 22px; }
    .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; margin-bottom: 22px; }
    .stat { padding: 14px 16px; border-radius: 16px; background: rgba(255,255,255,.04); border: 1px solid rgba(255,255,255,.08); }
    .stat .k { color: #9ca3af; font-size: 12px; }
    .stat .v { font-size: 24px; font-weight: 700; margin-top: 4px; }
    .links { display: flex; gap: 10px; flex-wrap: wrap; }
    .links a {
      text-decoration: none; color: #e5e7eb; font-size: 13px; font-weight: 600;
      padding: 9px 14px; border-radius: 12px; background: rgba(255,255,255,.07); border: 1px solid rgba(255,255,255,.1);
    }
    .links a:hover { background: rgba(255,255,255,.13); }
    .foot { margin-top: 18px; color: #6b7280; font-size: 12px; line-height: 1.5; }
  </style>
</head>
<body>
  <main class="card">
    <span class="pill"><span class="dot"></span>VetroWave Live Presence</span>
    <h1 id="total">${stats.total}</h1>
    <div class="sub" id="subtitle">${stats.total === 1 ? "person listening right now" : "people listening right now"}</div>
    <section class="grid">
      <div class="stat"><div class="k">Android App</div><div class="v" id="android">${stats.android}</div></div>
      <div class="stat"><div class="k">Windows Desktop</div><div class="v" id="pc">${stats.pc}</div></div>
    </section>
    <div class="links">
      <a href="https://github.com/priyanshuujoshi/VetroWave">VetroWave Android</a>
      <a href="https://github.com/priyanshuujoshi/VetroWave-Desktop">VetroWave Desktop</a>
    </div>
    <p class="foot">Anonymous session heartbeats only (random per-session UUID &amp; platform). No listening history or identity is stored. Auto-refreshes every 15s.</p>
  </main>
  <script>
    setInterval(async () => {
      try {
        const r = await fetch('/api/stats/live?format=json', { cache: 'no-store' });
        if (!r.ok) return;
        const d = await r.json();
        document.getElementById('total').textContent = d.total;
        document.getElementById('android').textContent = d.android;
        document.getElementById('pc').textContent = d.pc;
        document.getElementById('subtitle').textContent = d.total === 1 ? 'person listening right now' : 'people listening right now';
      } catch {}
    }, 15000);
  </script>
</body>
</html>`;
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";

    if (request.method === "GET" && path === "/health") {
      return Response.json({ ok: true, service: "vetrowave-presence" });
    }

    if (request.method === "POST" && path === "/api/presence") {
      if (request.headers.get("Origin")) {
        return Response.json({ error: "Origin header not permitted" }, { status: 403 });
      }
      let payload;
      try {
        payload = await request.json();
      } catch {
        return Response.json({ error: "Invalid JSON" }, { status: 400 });
      }
      const id = typeof payload?.id === "string" ? payload.id.trim() : "";
      const platformRaw = typeof payload?.platform === "string" ? payload.platform.trim().toLowerCase() : "";
      const open = payload?.open;
      if (!id || id.length > 128 || !/^[A-Za-z0-9._:-]+$/.test(id)) {
        return Response.json({ error: "Invalid install id" }, { status: 400 });
      }
      if (platformRaw !== "android" && platformRaw !== "pc") {
        return Response.json({ error: "Invalid platform" }, { status: 400 });
      }
      if (typeof open !== "boolean") {
        return Response.json({ error: "Invalid open flag" }, { status: 400 });
      }
      const shardCount = await env.PRESENCE_SHARD.getByName(platformRaw).heartbeat(id, open);
      return Response.json(
        { ok: true, intervalSec: INTERVAL_SEC, platform: platformRaw, activeInPlatform: shardCount },
        { headers: { "Cache-Control": "no-store" } }
      );
    }

    if (request.method === "GET" && (path === "/api/stats/live/badge.svg" || path === "/badge.svg")) {
      const stats = await readCounts(env);
      return new Response(renderBadgeSvg(stats.total), {
        headers: {
          "Content-Type": "image/svg+xml; charset=utf-8",
          "Cache-Control": "no-cache, no-store, max-age=0, must-revalidate",
          Pragma: "no-cache",
          Expires: "0",
        },
      });
    }

    if (request.method === "GET" && (path === "/api/stats/live" || path === "/")) {
      const stats = await readCounts(env);
      const accept = request.headers.get("Accept") || "";
      if (url.searchParams.get("format") === "json" || (!accept.includes("text/html") && accept.includes("application/json"))) {
        return Response.json(
          { ...stats, windowSec: Math.round(WINDOW_MS / 1000), updatedAt: new Date().toISOString() },
          {
            headers: {
              "Cache-Control": "no-store",
              "Access-Control-Allow-Origin": "*",
            },
          }
        );
      }
      return new Response(renderHtml(stats), {
        headers: {
          "Content-Type": "text/html; charset=utf-8",
          "Cache-Control": "no-store",
        },
      });
    }

    return Response.json({ error: "Not found" }, { status: 404 });
  },
};
