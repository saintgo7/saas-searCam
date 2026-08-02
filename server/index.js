'use strict';

const crypto = require('crypto');
const express = require('express');
const cors = require('cors');

const app = express();
const PORT = process.env.PORT || 3000;

// ── 설정 ─────────────────────────────────────────────────────────────────────
// 미설정 시 리포트 수신을 막고 교차 출처를 허용하지 않는다 (fail-closed).
const TOKEN_HEADER = 'x-searcam-token';
const REPORT_TOKEN = process.env.SEARCAM_REPORT_TOKEN || '';
const ALLOWED_ORIGINS = (process.env.SEARCAM_ALLOWED_ORIGINS || '')
  .split(',')
  .map((origin) => origin.trim())
  .filter(Boolean);
const REPORT_RATE_LIMIT = Number(process.env.SEARCAM_REPORT_RATE_LIMIT) || 30;  // 분당 허용 횟수
const RATE_WINDOW_MS = 60_000;

// ── In-memory store ──────────────────────────────────────────────────────────
let latestReport = null;          // 가장 최근 ScanReport JSON
const sseClients = new Set();     // 연결된 SSE 클라이언트 (웹 브라우저)
const rateBuckets = new Map();    // 클라이언트 IP → { count, resetAt }

// ── Middleware ───────────────────────────────────────────────────────────────
// 허용 목록 밖의 Origin에는 CORS 헤더를 붙이지 않아 브라우저가 응답을 차단하게 한다.
// 웹 대시보드는 nginx 동일 출처로 서빙되므로 목록이 비어 있어도 동작한다.
app.use(cors({
  origin: ALLOWED_ORIGINS,
  methods: ['GET', 'POST'],
  allowedHeaders: ['Content-Type', TOKEN_HEADER],
}));
app.use(express.json({ limit: '2mb' }));

// 리버스 프록시 뒤에서는 req.ip가 프록시 주소이므로 사실상 전역 한도로 동작한다.
function rateLimitReport(req, res, next) {
  const now = Date.now();
  const key = req.ip || 'unknown';
  const bucket = rateBuckets.get(key);

  if (!bucket || bucket.resetAt <= now) {
    rateBuckets.set(key, { count: 1, resetAt: now + RATE_WINDOW_MS });
    if (rateBuckets.size > 1000) {
      for (const [ip, entry] of rateBuckets) {
        if (entry.resetAt <= now) rateBuckets.delete(ip);
      }
    }
    return next();
  }

  if (bucket.count >= REPORT_RATE_LIMIT) {
    res.set('Retry-After', String(Math.ceil((bucket.resetAt - now) / 1000)));
    return res.status(429).json({ error: 'Too many reports' });
  }

  bucket.count += 1;
  next();
}

// 공유 토큰 헤더 검증 — Android 앱만 리포트를 올릴 수 있다.
function requireReportToken(req, res, next) {
  if (!REPORT_TOKEN) {
    console.warn('[auth] SEARCAM_REPORT_TOKEN 미설정 — 리포트 수신 거부');
    return res.status(503).json({ error: 'Report ingestion disabled' });
  }

  // 토큰 길이가 드러나지 않도록 해시로 고정 길이 비교
  const presented = crypto.createHash('sha256').update(req.get(TOKEN_HEADER) || '').digest();
  const expected = crypto.createHash('sha256').update(REPORT_TOKEN).digest();
  if (!crypto.timingSafeEqual(presented, expected)) {
    return res.status(401).json({ error: 'Unauthorized' });
  }

  next();
}

// ── POST /api/report  (Android → Server) ────────────────────────────────────
// Android 앱이 스캔 완료 후 ScanReport JSON을 전송한다.
app.post('/api/report', rateLimitReport, requireReportToken, (req, res) => {
  const report = req.body;

  // 객체(배열·원시값 제외) + id(문자열/숫자) 형태만 허용 — 비정상 페이로드 차단
  if (
    !report ||
    typeof report !== 'object' ||
    Array.isArray(report) ||
    (typeof report.id !== 'string' && typeof report.id !== 'number')
  ) {
    return res.status(400).json({ error: 'Invalid report: missing or invalid id' });
  }

  report.receivedAt = Date.now();
  latestReport = report;

  console.log(`[report] id=${report.id} score=${report.riskScore} devices=${report.devices?.length ?? 0}`);

  // SSE로 연결된 모든 웹 클라이언트에게 즉시 push
  const payload = `data: ${JSON.stringify(report)}\n\n`;
  for (const client of sseClients) {
    try { client.write(payload); } catch (_) { sseClients.delete(client); }
  }

  res.json({ ok: true, clientCount: sseClients.size });
});

// ── GET /api/report/latest  (Web → 최신 결과 polling) ───────────────────────
app.get('/api/report/latest', (req, res) => {
  if (!latestReport) {
    return res.status(404).json({ error: 'No report yet' });
  }
  res.json(latestReport);
});

// ── GET /api/report/stream  (SSE — 실시간 push to Web) ──────────────────────
app.get('/api/report/stream', (req, res) => {
  res.writeHead(200, {
    'Content-Type':  'text/event-stream',
    'Cache-Control': 'no-cache',
    'Connection':    'keep-alive',
    'X-Accel-Buffering': 'no',       // nginx 버퍼링 비활성화
  });

  // 연결 직후 최신 리포트가 있으면 즉시 전송
  if (latestReport) {
    res.write(`data: ${JSON.stringify(latestReport)}\n\n`);
  } else {
    res.write(': waiting for Android scan\n\n');
  }

  sseClients.add(res);
  console.log(`[sse] client connected (total: ${sseClients.size})`);

  // keep-alive ping (30초마다)
  const ping = setInterval(() => {
    try { res.write(': ping\n\n'); } catch (_) { clearInterval(ping); }
  }, 30_000);

  req.on('close', () => {
    clearInterval(ping);
    sseClients.delete(res);
    console.log(`[sse] client disconnected (total: ${sseClients.size})`);
  });
});

// ── GET /api/health ──────────────────────────────────────────────────────────
app.get('/api/health', (req, res) => {
  res.json({ ok: true, clients: sseClients.size, hasReport: !!latestReport });
});

// ── Start ────────────────────────────────────────────────────────────────────
// require로 불러오면 리스닝하지 않는다 (테스트에서 임의 포트로 띄우기 위함).
if (require.main === module) {
  app.listen(PORT, '0.0.0.0', () => {
    console.log(`SearCam API server listening on :${PORT}`);
  });
}

module.exports = app;
