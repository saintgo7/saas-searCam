'use strict';

const test = require('node:test');
const assert = require('node:assert');
const path = require('node:path');

const INDEX = path.join(__dirname, '..', 'index.js');
const ENV_KEYS = ['SEARCAM_REPORT_TOKEN', 'SEARCAM_ALLOWED_ORIGINS', 'SEARCAM_REPORT_RATE_LIMIT'];

const REPORT = { id: 'test-1', riskScore: 99, riskLevel: 'CRITICAL', devices: [] };

/**
 * 환경변수를 지정해 index.js를 새로 로드하고 임의 포트로 띄운다.
 * 설정은 모듈 로드 시점에 읽히므로 시나리오마다 캐시를 비운다.
 */
async function startServer(env) {
  for (const key of ENV_KEYS) delete process.env[key];
  Object.assign(process.env, env);
  delete require.cache[require.resolve(INDEX)];

  const app = require(INDEX);
  const server = app.listen(0);
  await new Promise((resolve) => server.once('listening', resolve));

  return {
    url: `http://127.0.0.1:${server.address().port}`,
    close: () => new Promise((resolve) => server.close(resolve)),
  };
}

function postReport(url, headers = {}) {
  return fetch(`${url}/api/report`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', ...headers },
    body: JSON.stringify(REPORT),
  });
}

test('토큰 미설정이면 리포트 수신을 거부한다 (fail-closed)', async () => {
  const s = await startServer({});
  try {
    const res = await postReport(s.url);
    assert.strictEqual(res.status, 503);

    const latest = await fetch(`${s.url}/api/report/latest`);
    assert.strictEqual(latest.status, 404);
  } finally {
    await s.close();
  }
});

test('토큰 없는/틀린 요청은 401이고 리포트가 저장되지 않는다', async () => {
  const s = await startServer({ SEARCAM_REPORT_TOKEN: 'correct-token' });
  try {
    assert.strictEqual((await postReport(s.url)).status, 401);
    assert.strictEqual((await postReport(s.url, { 'X-SearCam-Token': 'wrong' })).status, 401);

    const latest = await fetch(`${s.url}/api/report/latest`);
    assert.strictEqual(latest.status, 404);
  } finally {
    await s.close();
  }
});

test('올바른 토큰이면 리포트를 수신한다', async () => {
  const s = await startServer({ SEARCAM_REPORT_TOKEN: 'correct-token' });
  try {
    const res = await postReport(s.url, { 'X-SearCam-Token': 'correct-token' });
    assert.strictEqual(res.status, 200);
    assert.strictEqual((await res.json()).ok, true);

    const latest = await (await fetch(`${s.url}/api/report/latest`)).json();
    assert.strictEqual(latest.id, REPORT.id);
  } finally {
    await s.close();
  }
});

test('분당 허용 횟수를 넘으면 429로 차단한다', async () => {
  const s = await startServer({ SEARCAM_REPORT_TOKEN: 'correct-token', SEARCAM_REPORT_RATE_LIMIT: '3' });
  try {
    for (let i = 0; i < 3; i++) {
      assert.strictEqual((await postReport(s.url, { 'X-SearCam-Token': 'correct-token' })).status, 200);
    }
    const blocked = await postReport(s.url, { 'X-SearCam-Token': 'correct-token' });
    assert.strictEqual(blocked.status, 429);

    // 토큰 추측 시도도 같은 한도에 걸린다
    assert.strictEqual((await postReport(s.url, { 'X-SearCam-Token': 'wrong' })).status, 429);
  } finally {
    await s.close();
  }
});

test('허용 목록에 없는 Origin에는 CORS 헤더를 주지 않는다', async () => {
  const s = await startServer({ SEARCAM_ALLOWED_ORIGINS: 'https://cam.abada.co.kr' });
  try {
    const allowed = await fetch(`${s.url}/api/health`, { headers: { Origin: 'https://cam.abada.co.kr' } });
    assert.strictEqual(allowed.headers.get('access-control-allow-origin'), 'https://cam.abada.co.kr');

    const denied = await fetch(`${s.url}/api/health`, { headers: { Origin: 'https://evil.example.com' } });
    assert.strictEqual(denied.headers.get('access-control-allow-origin'), null);
  } finally {
    await s.close();
  }
});

test('허용 목록 미설정이면 어떤 Origin에도 CORS 헤더를 주지 않는다', async () => {
  const s = await startServer({});
  try {
    const res = await fetch(`${s.url}/api/health`, { headers: { Origin: 'https://cam.abada.co.kr' } });
    assert.strictEqual(res.headers.get('access-control-allow-origin'), null);
  } finally {
    await s.close();
  }
});
