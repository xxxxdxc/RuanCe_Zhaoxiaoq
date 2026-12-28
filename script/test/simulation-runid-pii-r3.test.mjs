// S1R-02 r3 新增（QA 冻结）：run_id 请求级关联（AUD-10）、失败响应口径、错误结构
// 矩阵、check_node.vm_pu 契约面与日志/响应 PII 断言（TC-12/TC-14/TC-15/TC-16）。
// 只增不改：本文件是新增冻结资产，不修改既有 7 个冻结文件的任何断言。
//
//   S1_CORE_LOG=<core.log 路径> node --test script/test/simulation-runid-pii-r3.test.mjs
//
// 契约依据（S1 r2）：
//   - api-contract §2 注记：请求体中的 run_id 被忽略（§3.1 服务端生成，UUID v4）；
//   - §3.1 出现范围：成功与未收敛 200 均含 run_id；非 200 错误响应不承诺返回
//     run_id（S1R-10 §2.6 规则 1：不承诺 ≠ 必须缺席，对非 200 响应体不作 run_id
//     存在性/缺席断言，只断言状态码与平台错误结构）；
//   - SAD §3.4：run_id 在控制器收到请求时生成（先于调用服务），失败路径同一
//     run_id 仍可从日志关联（AUD-10 验收口径）；
//   - SRS PBI-004/AC04（AUD-09）：页面与日志不暴露账号邮箱等 PII（对日志文件
//     增量与响应体断言）；
//   - api-contract §3 字段表：check_node.vm_pu 与 buses[].vm_pu 为服务端响应面
//     字段（p.u.，6 位小数）——L2 三键收窄是展示层口径（S1R-10 §2.7 已确认）。
//
// 账号使用仓库公开演示账号（smoke.sh 同源）：tenant@sconnect.org/tenant
// （授权运行）、customer@sconnect.org/customer（无 SIMULATION:WRITE → 403）。
// 可用 S1_API_TENANT_USER/S1_API_TENANT_PASSWORD、S1_API_USER/S1_API_PASSWORD 覆盖。
// 后端不可达时用例整体跳过（t.skip），不让环境故障伪装成契约失败；
// S1_CORE_LOG 未提供时，日志文件断言用例单独跳过并单列（环境项，不算有效 RED）。
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { before, test } from 'node:test';

const BASE = (process.env.S1_API_BASE || 'http://localhost:28180').replace(/\/$/, '');
const TENANT_USER = process.env.S1_API_TENANT_USER || 'tenant@sconnect.org';
const TENANT_PASSWORD = process.env.S1_API_TENANT_PASSWORD || 'tenant';
const CUSTOMER_USER = process.env.S1_API_USER || 'customer@sconnect.org';
const CUSTOMER_PASSWORD = process.env.S1_API_PASSWORD || 'customer';
const CORE_LOG = process.env.S1_CORE_LOG || '';

const UUID_V4_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
const UUID_V4_FIND = /[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}/;
const FAKE_CLIENT_RUN_ID = '00000000-0000-4000-8000-000000000000';

let tenantToken = null;
let customerToken = null;
let skipReason = null;

async function login(username, password) {
  const response = await fetch(`${BASE}/api/auth/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username, password }),
    signal: AbortSignal.timeout(5000),
  });
  if (!response.ok) return null;
  const body = await response.json();
  return body.token || null;
}

async function call(method, path, { auth = tenantToken, body } = {}) {
  const headers = {};
  if (auth) headers['X-Authorization'] = `Bearer ${auth}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const response = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : typeof body === 'string' ? body : JSON.stringify(body),
    signal: AbortSignal.timeout(120_000),
  });
  const text = await response.text();
  let json;
  try { json = text ? JSON.parse(text) : undefined; } catch { json = undefined; }
  return { status: response.status, text, json };
}

async function runOk() {
  const response = await call('POST', '/api/simulation/run', { body: { case_id: 'ieee9_wscc' } });
  assert.equal(response.status, 200, `HTTP 状态应为 200，实际 ${response.status}: ${response.text.slice(0, 200)}`);
  return response;
}

function logDelta(beforeSize) {
  if (!CORE_LOG) return null;
  const size = fs.statSync(CORE_LOG).size;
  if (size < beforeSize) return ''; // 日志轮转/截断：按空窗口处理并在用例内注明
  const handle = fs.openSync(CORE_LOG, 'r');
  const buffer = Buffer.alloc(size - beforeSize);
  fs.readSync(handle, buffer, 0, buffer.length, beforeSize);
  fs.closeSync(handle);
  return buffer.toString('utf8');
}

function logSize() {
  return CORE_LOG ? fs.statSync(CORE_LOG).size : null;
}

function requireBackend(t) {
  if (tenantToken) return true;
  t.skip(skipReason || '后端不可用');
  return false;
}

function requireCoreLog(t) {
  if (CORE_LOG && fs.existsSync(CORE_LOG)) return true;
  t.skip('未提供 S1_CORE_LOG（运行日志文件路径），日志文件面断言跳过——环境项单列，不算有效 RED');
  return false;
}

before(async () => {
  try {
    tenantToken = await login(TENANT_USER, TENANT_PASSWORD);
    customerToken = await login(CUSTOMER_USER, CUSTOMER_PASSWORD);
    if (!tenantToken) skipReason = `授权账号登录失败（${TENANT_USER}），账号/部署配置问题，不是契约结论`;
    if (!customerToken) skipReason = `无权限对照账号登录失败（${CUSTOMER_USER}）`;
  } catch (error) {
    skipReason = `后端不可达 ${BASE}: ${error.message}`;
  }
});

// ---------------------------------------------------------------------------
// TC-15（R3-d）：run_id 请求级生成——请求体伪 run_id 被忽略（契约 §2 注记）
// ---------------------------------------------------------------------------
test('请求体伪 run_id 被忽略：响应 run_id 为服务端生成的 UUID v4（PBI-004/AC03 生成来源）', async (t) => {
  if (!requireBackend(t)) return;
  const response = await call('POST', '/api/simulation/run', {
    body: { case_id: 'ieee9_wscc', run_id: FAKE_CLIENT_RUN_ID },
  });
  assert.equal(response.status, 200, `HTTP 状态应为 200，实际 ${response.status}`);
  const runId = response.json?.run_id;
  assert.ok(typeof runId === 'string' && UUID_V4_RE.test(runId), `响应必须含服务端 UUID v4 run_id，实际 ${runId}`);
  assert.notEqual(runId, FAKE_CLIENT_RUN_ID, '服务端 run_id 不得取用请求体伪值');
});

// ---------------------------------------------------------------------------
// TC-11 日志面补自动化（R3-d 成功面）：响应 run_id 与控制器日志行严格相等
// ---------------------------------------------------------------------------
test('成功响应 run_id 与控制器日志行严格相等（契约 §3.1 日志关联）', async (t) => {
  if (!requireBackend(t)) return;
  if (!requireCoreLog(t)) return;
  const beforeSize = logSize();
  const response = await runOk();
  const delta = logDelta(beforeSize);
  assert.ok(delta && delta.includes('Simulation run:'), '运行日志增量必须包含 Simulation run 行');
  const logged = delta.match(/Simulation run: run_id=([0-9a-f-]{36})/);
  assert.ok(logged, '运行日志行必须携带 run_id=<uuid> 字段');
  assert.equal(logged[1], response.json.run_id, '日志行 run_id 必须与响应 run_id 严格相等');
});

// ---------------------------------------------------------------------------
// TC-14（R3-c 失败面）：内核域失败（未知算例 404）后，日志仍出现请求级 run_id
// ---------------------------------------------------------------------------
test('内核域失败（未知算例 404）后日志仍可关联请求级 run_id（AUD-10 失败面）', async (t) => {
  if (!requireBackend(t)) return;
  if (!requireCoreLog(t)) return;
  const beforeSize = logSize();
  const response = await call('POST', '/api/simulation/run', { body: { case_id: 'no_such_case_r3' } });
  assert.equal(response.status, 404, `未知算例应为 404，实际 ${response.status}`);
  // S1R-10 §2.6 规则 1：非 200 响应不承诺 run_id——只断言状态码与错误结构，
  // 不对响应体 run_id 作存在性/缺席断言。
  const delta = logDelta(beforeSize);
  t.diagnostic(`404 窗口日志增量 ${delta ? delta.split('\n').length : 0} 行`);
  assert.ok(delta && UUID_V4_FIND.test(delta),
    '内核域失败路径的日志增量应出现请求级 run_id（UUID v4）——'
    + 'SAD §3.4 生成先于服务调用，AUD-10：内核错误时同一 run_id 仍可关联日志');
});

// ---------------------------------------------------------------------------
// 非 200 错误结构逐类断言（S1R-10 §2.6 逐类表）：状态码 + 平台错误结构 errorCode，
// 不作 run_id 断言
// ---------------------------------------------------------------------------
test('非 200 错误结构逐类断言：400/31、404/32、401/10、403/20（不作 run_id 断言）', async (t) => {
  if (!requireBackend(t)) return;

  const badParams = await call('POST', '/api/simulation/run', { body: '{}' });
  assert.equal(badParams.status, 400, '参数缺失应 400');
  assert.equal(badParams.json?.errorCode, 31, '400 应携带 errorCode=31 BAD_REQUEST_PARAMS');

  const unknown = await call('POST', '/api/simulation/run', { body: { case_id: 'no_such_case_r3' } });
  assert.equal(unknown.status, 404, '未知算例应 404');
  assert.equal(unknown.json?.errorCode, 32, '404 应携带 errorCode=32 ITEM_NOT_FOUND');

  const anonymous = await call('POST', '/api/simulation/run', { auth: null, body: { case_id: 'ieee9_wscc' } });
  assert.equal(anonymous.status, 401, '未登录应 401');
  assert.equal(anonymous.json?.errorCode, 10, '401 应携带 errorCode=10 AUTHENTICATION');

  assert.ok(customerToken, '无权限对照账号未登录成功（环境项）');
  const denied = await call('POST', '/api/simulation/run', {
    auth: customerToken,
    body: { case_id: 'ieee9_wscc' },
  });
  assert.equal(denied.status, 403, '无 SIMULATION:WRITE 应 403');
  assert.equal(denied.json?.errorCode, 20, '403 应携带 errorCode=20 PERMISSION_DENIED');
  assert.equal(denied.json?.converged, undefined, '403 不得返回计算结果');
});

// ---------------------------------------------------------------------------
// TC-16（R3-f）：check_node.vm_pu / buses[].vm_pu 契约面（S1R-10 §2.7 落 L3/L4）
// ---------------------------------------------------------------------------
test('check_node.vm_pu 与 buses[].vm_pu 按契约保留于服务端响应（p.u. 6 位小数）', async (t) => {
  if (!requireBackend(t)) return;
  const body = (await runOk()).json;

  const vmPu = body.check_node?.vm_pu;
  assert.ok(typeof vmPu === 'number' && Number.isFinite(vmPu), 'check_node.vm_pu 必须是有限数值（契约 §3）');
  assert.ok(!/\.\d{7,}/.test(String(vmPu)), `check_node.vm_pu 不得超过 6 位小数，实际 ${vmPu}`);
  assert.ok(Math.abs(vmPu - 0.975472) < 1e-6, `check_node.vm_pu 应与参考 0.975472 一致，实际 ${vmPu}`);

  assert.ok(Array.isArray(body.buses) && body.buses.length === 9, 'buses 应为 9 行');
  const byId = new Map(body.buses.map((bus) => [bus.id, bus]));
  for (const id of [1, 2, 3, 4, 5, 6, 7, 8, 9]) {
    const bus = byId.get(id);
    assert.ok(bus, `缺少 Bus ${id}`);
    assert.ok(typeof bus.vm_pu === 'number' && Number.isFinite(bus.vm_pu), `Bus ${id}.vm_pu 必须是有限数值`);
    assert.ok(!/\.\d{7,}/.test(String(bus.vm_pu)), `Bus ${id}.vm_pu 不得超过 6 位小数，实际 ${bus.vm_pu}`);
  }
  assert.equal(body.check_node.vm_pu, byId.get(5).vm_pu, 'check_node.vm_pu 必须与 buses[5].vm_pu 同值同源');
});

// ---------------------------------------------------------------------------
// TC-12（R3-a）：日志文件面 + 响应面 PII 断言（SRS PBI-004/AC04；AUD-09）
// ---------------------------------------------------------------------------
test('授权运行的日志增量与响应不出现账号邮箱原文（AC04 日志文件面）', async (t) => {
  if (!requireBackend(t)) return;
  if (!requireCoreLog(t)) return;
  const beforeSize = logSize();
  const response = await runOk();
  const delta = logDelta(beforeSize);
  assert.ok(delta && delta.includes('Simulation run:'), '运行日志增量必须包含 Simulation run 行（证据行存在）');
  // AUD-09 基线 RED：候选 INFO 行原样写 currentUser.getEmail()。
  assert.ok(!delta.includes(TENANT_USER), `运行日志不得出现账号邮箱原文（发现于授权运行增量）`);
  assert.ok(!response.text.includes(TENANT_USER), '响应体不得出现账号邮箱原文');
});

test('权限拒绝（403）的日志增量不出现账号邮箱原文（AC04 拒绝路径面）', async (t) => {
  if (!requireBackend(t)) return;
  if (!requireCoreLog(t)) return;
  assert.ok(customerToken, '无权限对照账号未登录成功（环境项）');
  const beforeSize = logSize();
  const response = await call('POST', '/api/simulation/run', {
    auth: customerToken,
    body: { case_id: 'ieee9_wscc' },
  });
  assert.equal(response.status, 403, `无 SIMULATION:WRITE 应 403，实际 ${response.status}`);
  const delta = logDelta(beforeSize);
  assert.ok(delta && delta.includes('Simulation run denied'), '拒绝日志增量必须包含 Simulation run denied 行（证据行存在）');
  // AUD-09 基线 RED：候选 WARN 拒绝行原样写 currentUser.getEmail()。
  assert.ok(!delta.includes(CUSTOMER_USER), '拒绝日志不得出现账号邮箱原文');
});
