// S1R-02 R3-e：401 有控复现（只读标准复现，SM 恢复增量⑤改法）
// 在 devops S1R-01 固化的同一实例（dev-host-core 28180 @f903e4a）上，以正常登录
// + 后续请求逐形态复现 401/10 vs 401/11 vs 403；不回显 token，只记录状态码与
// errorCode。产出「人工 401 根因归类」报告的原始数据。
//
//   node sprints/S1/runs/S1R-02/tools/401-repro.mjs
//
// 账号为仓库公开演示账号（smoke.sh 同源）：tenant@sconnect.org/tenant、
// customer@sconnect.org/customer。不新建账号、不改权限、只读复现（除登录会话
// 写入与一次标准仿真运行外无任何状态变更）。
const BASE = process.env.S1_API_BASE || 'http://localhost:28180';

const results = [];
function record(step, desc, { status, errorCode, message, note = '' } = {}) {
  results.push({ step, desc, status, errorCode, message, note });
  const mask = message ? ` message="${String(message).slice(0, 60)}"` : '';
  console.log(`[${step}] ${desc} -> HTTP ${status ?? '-'}${errorCode !== undefined ? ` errorCode=${errorCode}` : ''}${mask}${note ? ` (${note})` : ''}`);
}

async function login(username, password) {
  const response = await fetch(`${BASE}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
    signal: AbortSignal.timeout(8000),
  });
  const body = await response.json().catch(() => ({}));
  return { status: response.status, token: body.token || null, refreshToken: body.refreshToken || null };
}

async function call(method, path, { headers = {}, body } = {}) {
  const response = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
    signal: AbortSignal.timeout(120_000),
  });
  const text = await response.text();
  let json;
  try { json = JSON.parse(text); } catch { json = undefined; }
  return { status: response.status, json, text };
}

function maskToken(token) {
  return token ? `(len=${token.length}，不回显任何字符)` : '(null)';
}

const tenant = await login('tenant@sconnect.org', 'tenant');
console.log(`[S0] 正常登录 tenant：HTTP ${tenant.status}，token 字段存在=${Boolean(tenant.token)}（${maskToken(tenant.token)}，不回显）`);
if (!tenant.token) {
  console.log('登录失败，终止复现（环境项，不算 RED）');
  process.exit(2);
}

// T1 正常后续请求：X-Authorization: Bearer <token>
const t1 = await call('GET', '/api/auth/user', { headers: { 'X-Authorization': `Bearer ${tenant.token}` } });
record('T1', 'GET /api/auth/user  X-Authorization: Bearer <登录token字段>', {
  status: t1.status, errorCode: t1.json?.errorCode,
  message: t1.status === 200 ? `email=${t1.json?.email}` : t1.json?.message,
});

// T2 双头对照：Authorization: Bearer <token>（不与 X-Authorization 并发）
const t2 = await call('GET', '/api/auth/user', { headers: { Authorization: `Bearer ${tenant.token}` } });
record('T2', 'GET /api/auth/user  Authorization: Bearer <登录token字段>（双头对照）', {
  status: t2.status, errorCode: t2.json?.errorCode,
  message: t2.status === 200 ? `email=${t2.json?.email}` : t2.json?.message,
});

// T3 标准 run（真实计算一次，链路证据）
const t3 = await call('POST', '/api/simulation/run', {
  headers: { 'X-Authorization': `Bearer ${tenant.token}`, 'Content-Type': 'application/json' },
  body: { case_id: 'ieee9_wscc' },
});
record('T3', 'POST /api/simulation/run  X-Authorization: Bearer <token>', {
  status: t3.status, errorCode: t3.json?.errorCode,
  message: t3.status === 200 ? `converged=${t3.json?.converged} run_id=${t3.json?.run_id}` : t3.json?.message,
});

// T4 错误形态：无令牌
const t4 = await call('GET', '/api/auth/user', {});
record('T4', 'GET /api/auth/user  无令牌', { status: t4.status, errorCode: t4.json?.errorCode, message: t4.json?.message });

// T5 错误形态：非 JWT 垃圾令牌
const t5 = await call('GET', '/api/auth/user', { headers: { 'X-Authorization': 'Bearer not-a-jwt-garbage' } });
record('T5', 'GET /api/auth/user  Bearer not-a-jwt-garbage', { status: t5.status, errorCode: t5.json?.errorCode, message: t5.json?.message });

// T6 错误形态：格式合法但签名被篡改的 JWT（改末段一位）
const parts = tenant.token.split('.');
const tampered = parts.length === 3
  ? `${parts[0]}.${parts[1]}.${parts[2].slice(0, -1)}${parts[2].endsWith('a') ? 'b' : 'a'}`
  : 'malformed';
const t6 = await call('GET', '/api/auth/user', { headers: { 'X-Authorization': `Bearer ${tampered}` } });
record('T6', 'GET /api/auth/user  Bearer <签名篡改 JWT>', { status: t6.status, errorCode: t6.json?.errorCode, message: t6.json?.message });

// T7 错误形态：把 refreshToken 当 access token 用（AUD-08 假设的典型操作错误）
if (tenant.refreshToken) {
  const t7 = await call('GET', '/api/auth/user', { headers: { 'X-Authorization': `Bearer ${tenant.refreshToken}` } });
  record('T7', 'GET /api/auth/user  Bearer <refreshToken 当 access token>', { status: t7.status, errorCode: t7.json?.errorCode, message: t7.json?.message });
} else {
  record('T7', 'GET /api/auth/user  Bearer <refreshToken 当 access token>', { note: '登录响应无 refreshToken 字段，跳过' });
}

// T8 错误形态：Bearer 前缀缺失（裸 token）
const t8 = await call('GET', '/api/auth/user', { headers: { 'X-Authorization': tenant.token } });
record('T8', 'GET /api/auth/user  X-Authorization: <裸 token 无 Bearer 前缀>', { status: t8.status, errorCode: t8.json?.errorCode, message: t8.json?.message });

// T9 403 形态：已登录但无 SIMULATION:WRITE（customer 演示账号）
const customer = await login('customer@sconnect.org', 'customer');
if (customer.token) {
  const t9 = await call('POST', '/api/simulation/run', {
    headers: { 'X-Authorization': `Bearer ${customer.token}`, 'Content-Type': 'application/json' },
    body: { case_id: 'ieee9_wscc' },
  });
  record('T9', 'POST /api/simulation/run  customer（无 SIMULATION:WRITE）', { status: t9.status, errorCode: t9.json?.errorCode, message: t9.json?.message });
} else {
  record('T9', 'POST /api/simulation/run  customer（无 SIMULATION:WRITE）', { note: 'customer 登录失败，跳过（环境项）' });
}

console.log('\n== 汇总（不含任何 token 内容）==');
for (const r of results) {
  console.log(`${r.step} | ${r.desc} | HTTP ${r.status ?? '-'} | errorCode=${r.errorCode ?? '-'} | ${r.note || ''}`);
}
console.log('\n注：401/11（JWT_TOKEN_EXPIRED）未在窗口内自然构造（无过期样本，见报告）；错误码定义见 SconnectErrorCode（10=AUTHENTICATION，11=JWT_TOKEN_EXPIRED，20=PERMISSION_DENIED）。');
