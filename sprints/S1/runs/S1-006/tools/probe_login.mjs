// S1-006 QA probe: check core health + demo login shape (no credential values printed).
// Reads endpoint/base from S1_API_BASE (default http://localhost:28180).
const BASE = (process.env.S1_API_BASE || 'http://localhost:28180').replace(/\/$/, '');
const USER = process.env.PROBE_USER || 'tenant@sconnect.org';
const PASSWORD = process.env.PROBE_PASSWORD || '';

async function main() {
  const health = await fetch(`${BASE}/actuator/health`, { signal: AbortSignal.timeout(8000) });
  const healthText = await health.text();
  console.log('health_status=', health.status, 'body=', healthText.slice(0, 200));

  const login = await fetch(`${BASE}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username: USER, password: PASSWORD }),
    signal: AbortSignal.timeout(8000),
  });
  const loginText = await login.text();
  let shape = 'non-json';
  let hasToken = false;
  let tokenLen = 0;
  try {
    const json = JSON.parse(loginText);
    shape = Object.keys(json).sort().join(',');
    hasToken = typeof json.token === 'string' && json.token.length > 0;
    tokenLen = hasToken ? json.token.length : 0;
  } catch {}
  console.log('login_status=', login.status, 'field_names=', shape, 'has_token=', hasToken, 'token_len=', tokenLen);
}
main().catch((e) => { console.error('probe_error=', e.message); process.exit(1); });
