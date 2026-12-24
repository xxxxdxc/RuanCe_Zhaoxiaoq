// S1-005 新增 API 集成测试：直接调用真实 POST /api/simulation/run 验证九节点契约、
// run_id 与收敛证据元数据、权限（401/403）语义。
// 需要已启动的候选后端（默认 http://localhost:28180，可用 S1_API_BASE 覆盖）。
//
//   node --test script/test/simulation-nine-node-api.test.mjs
//
// 账号默认使用 README 公开的演示账号；可用 S1_API_USER / S1_API_PASSWORD 覆盖。
// 无权限账号（无 SIMULATION:WRITE）用 S1_API_NOAUTH_USER / S1_API_NOAUTH_PASSWORD 提供，
// 未提供时该用例 t.skip（权限矩阵凭据属受控环境，不在公开仓库写死）。
// 后端不可达时用例整体跳过（t.skip），不能让环境故障伪装成接口失败。
// 这些用例对应 S1 r2 PBI-001/AC01–05、PBI-004/AC01、AC03 的核心契约断言。
import assert from 'node:assert/strict';
import { before, test } from 'node:test';

const BASE = (process.env.S1_API_BASE || 'http://localhost:28180').replace(/\/$/, '');
const USER = process.env.S1_API_USER || 'customer@sconnect.org';
const PASSWORD = process.env.S1_API_PASSWORD || 'customer';
const NOAUTH_USER = process.env.S1_API_NOAUTH_USER || '';
const NOAUTH_PASSWORD = process.env.S1_API_NOAUTH_PASSWORD || '';

const REFERENCE_KV = {
  1: 345.0, 2: 345.0, 3: 345.0, 4: 340.5174, 5: 336.5379,
  6: 346.1645, 7: 340.0475, 8: 343.6839, 9: 330.3793,
};
const REFERENCE_VM_PU = {
  1: 1.0, 2: 1.0, 3: 1.0, 4: 0.987007, 5: 0.975472,
  6: 1.003375, 7: 0.985645, 8: 0.996185, 9: 0.957621,
};
const UUID_V4_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

let token = null;
let noAuthToken = null;
let skipReason = null;

async function call(method, path, { auth = token, body } = {}) {
  const headers = {};
  if (auth) headers['X-Authorization'] = `Bearer ${auth}`;
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const response = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : typeof body === 'string' ? body : JSON.stringify(body),
    signal: AbortSignal.timeout(30_000),
  });
  const text = await response.text();
  let json;
  try { json = text ? JSON.parse(text) : undefined; } catch { json = undefined; }
  return { status: response.status, text, json };
}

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

before(async () => {
  try {
    token = await login(USER, PASSWORD);
    if (!token) {
      skipReason = `登录失败（账号/部署配置问题，不是契约结论）`;
      return;
    }
    if (NOAUTH_USER && NOAUTH_PASSWORD) {
      noAuthToken = await login(NOAUTH_USER, NOAUTH_PASSWORD);
    }
  } catch (error) {
    skipReason = `后端不可达 ${BASE}: ${error.message}`;
  }
});

function requireBackend(t) {
  if (token) return true;
  t.skip(skipReason || '后端不可用');
  return false;
}

async function runOk(t) {
  const response = await call('POST', '/api/simulation/run', { body: { case_id: 'ieee9_wscc' } });
  assert.equal(response.status, 200, `HTTP 状态应为 200，实际 ${response.status}: ${response.text.slice(0, 200)}`);
  return response;
}

test('真实 API 成功响应包含完整九节点、60 Hz 与一致的 Bus 5（SC31-01/TC-SC31-01）', async (t) => {
  if (!requireBackend(t)) return;
  const response = await runOk(t);
  const body = response.json;

  assert.ok(!/\bNaN\b|\bInfinity\b/.test(response.text), '合法 JSON 不应出现裸 NaN/Infinity');
  assert.equal(body.case_id, 'ieee9_wscc');
  assert.equal(body.f_hz, 60);
  assert.equal(body.converged, true);
  assert.ok(String(body.tool || '').startsWith('pandapower 3.5.6'), `计算工具应为 pandapower 3.5.6，实际 ${body.tool}`);

  assert.ok(Array.isArray(body.buses), 'buses 必须是数组');
  assert.equal(body.buses.length, 9);
  const ids = body.buses.map((bus) => bus.id);
  assert.deepEqual([...ids].sort((a, b) => a - b), [1, 2, 3, 4, 5, 6, 7, 8, 9], '编号集合必须严格为 1—9');
  assert.equal(new Set(ids).size, 9, '编号不得重复');

  const byId = new Map(body.buses.map((bus) => [bus.id, bus]));
  const bus5 = byId.get(5);
  assert.equal(body.check_node.bus_id, 5);
  assert.equal(body.check_node.unit, 'kV');
  assert.equal(body.check_node.voltage_kv, bus5.voltage_kv, 'check_node 必须来自同次结果的 Bus 5');
  assert.equal(body.check_node.vm_pu, bus5.vm_pu);
});

test('真实 API 成功响应包含 UUID v4 run_id 与收敛证据元数据（PBI-004/AC01）', async (t) => {
  if (!requireBackend(t)) return;
  const body = (await runOk(t)).json;

  assert.ok(typeof body.run_id === 'string' && body.run_id.length > 0, '成功响应必须包含 run_id');
  assert.match(body.run_id, UUID_V4_RE, `run_id 必须是 UUID v4 小写，实际 ${body.run_id}`);

  assert.ok(typeof body.tool === 'string' && body.tool.startsWith('pandapower 3.5.6'), `tool 缺失或版本不符: ${body.tool}`);
  assert.equal(body.algorithm, 'nr', 'algorithm 必须为 nr');
  assert.equal(body.base_mva, 100.0, 'base_mva 必须为 100.0');
  assert.equal(body.f_hz, 60, 'f_hz 必须为 60');

  assert.ok(Number.isInteger(body.elapsed_ms) && body.elapsed_ms >= 0, `elapsed_ms 必须是整数且非负，实际 ${body.elapsed_ms}`);
});

test('九节点逐项与独立参考值相对误差均 ≤ 0.5%（SC31-02 / SC02）', async (t) => {
  if (!requireBackend(t)) return;
  const body = (await runOk(t)).json;
  const byId = new Map(body.buses.map((bus) => [bus.id, bus]));

  const rows = [];
  for (const id of [1, 2, 3, 4, 5, 6, 7, 8, 9]) {
    const bus = byId.get(id);
    assert.ok(bus, `缺少 Bus ${id}`);
    assert.equal(typeof bus.voltage_kv, 'number');
    assert.ok(Number.isFinite(bus.voltage_kv) && bus.voltage_kv > 0, `Bus ${id} 电压必须是有限正数`);
    const reference = REFERENCE_KV[id];
    const errorPct = Math.abs(bus.voltage_kv - reference) / reference * 100;
    rows.push(`Bus ${id}: api=${bus.voltage_kv} ref=${reference} err=${errorPct.toFixed(4)}%`);
    assert.ok(errorPct <= 0.5, `Bus ${id} 相对误差 ${errorPct.toFixed(4)}% 超过 0.5%`);
    assert.ok(
      Math.abs(bus.vm_pu - REFERENCE_VM_PU[id]) <= 0.01,
      `Bus ${id} 标幺值 ${bus.vm_pu} 与参考 ${REFERENCE_VM_PU[id]} 偏差过大`,
    );
  }
  t.diagnostic(rows.join('\n'));
});

test('连续五次真实运行均成功、无追加且每节点电压稳定、run_id 互不相同（SC05 / AC04 / PBI-004/AC03）', async (t) => {
  if (!requireBackend(t)) return;
  const perBus = new Map();
  const durations = [];
  const runIds = new Set();
  for (let run = 1; run <= 5; run++) {
    const started = Date.now();
    const response = await call('POST', '/api/simulation/run', { body: { case_id: 'ieee9_wscc' } });
    durations.push(Date.now() - started);
    assert.equal(response.status, 200, `第 ${run} 次运行 HTTP 应为 200，实际 ${response.status}`);
    const body = response.json;
    assert.equal(body.converged, true, `第 ${run} 次应 converged=true`);
    assert.equal(body.case_id, 'ieee9_wscc');
    assert.equal(body.f_hz, 60);
    assert.match(body.run_id, UUID_V4_RE, `第 ${run} 次 run_id 必须为 UUID v4`);
    runIds.add(body.run_id);
    assert.ok(Array.isArray(body.buses), `第 ${run} 次 buses 必须是数组`);
    assert.equal(body.buses.length, 9, `第 ${run} 次应恰好 9 行，不追加`);
    const ids = body.buses.map((bus) => bus.id).sort((a, b) => a - b);
    assert.deepEqual(ids, [1, 2, 3, 4, 5, 6, 7, 8, 9], `第 ${run} 次编号集合应为 1—9`);
    for (const bus of body.buses) {
      const values = perBus.get(bus.id) || [];
      values.push(bus.voltage_kv);
      perBus.set(bus.id, values);
    }
  }
  assert.equal(runIds.size, 5, '五次运行 run_id 必须互不相同（服务端唯一）');
  const rows = [];
  for (const id of [1, 2, 3, 4, 5, 6, 7, 8, 9]) {
    const values = perBus.get(id);
    assert.equal(values?.length, 5, `Bus ${id} 应五次均有值`);
    const spread = Math.max(...values) - Math.min(...values);
    rows.push(`Bus ${id}: ${values.join(', ')} range=${spread}`);
    assert.ok(spread <= 0.000001, `Bus ${id} 五次极差 ${spread} 超过 0.000001 kV`);
  }
  t.diagnostic(`五次耗时(ms): ${durations.join(', ')}\n${rows.join('\n')}`);
});

test('Bus 5 旧查询语义保持兼容（SC31-03 / SC03）', async (t) => {
  if (!requireBackend(t)) return;
  const body = (await runOk(t)).json;
  assert.equal(body.check_node.bus_id, 5);
  assert.equal(body.check_node.unit, 'kV');
  assert.ok(Math.abs(body.check_node.voltage_kv - 336.5379) < 1e-4, `实际 ${body.check_node.voltage_kv}`);
  assert.ok(Math.abs(body.check_node.vm_pu - 0.975472) < 1e-6, `实际 ${body.check_node.vm_pu}`);
});

test('请求校验与鉴权保持原语义：400/404/401（SC33 / SC36）', async (t) => {
  if (!requireBackend(t)) return;

  for (const [label, body] of [
    ['空对象', '{}'],
    ['case_id 空白', '{"case_id":"   "}'],
    ['case_id 数字', '{"case_id":123}'],
    ['非对象数组', '[{"case_id":"ieee9_wscc"}]'],
  ]) {
    const response = await call('POST', '/api/simulation/run', { body });
    assert.equal(response.status, 400, `${label} 应返回 400，实际 ${response.status}`);
  }

  const unknown = await call('POST', '/api/simulation/run', { body: { case_id: 'no_such_case' } });
  assert.equal(unknown.status, 404, `不存在的合法算例应返回 404，实际 ${unknown.status}`);

  const anonymous = await call('POST', '/api/simulation/run', { auth: null, body: { case_id: 'ieee9_wscc' } });
  assert.equal(anonymous.status, 401, `无令牌应返回 401，实际 ${anonymous.status}`);
});

test('无 SIMULATION:WRITE 的已登录账号运行返回 403 且无计算结果（AC05 / SC09）', async (t) => {
  if (!requireBackend(t)) return;
  if (!noAuthToken) {
    t.skip('未提供无权限账号凭据（S1_API_NOAUTH_USER/S1_API_NOAUTH_PASSWORD），权限矩阵 403 待受控账号就绪后补测');
    return;
  }
  const response = await call('POST', '/api/simulation/run', {
    auth: noAuthToken,
    body: { case_id: 'ieee9_wscc' },
  });
  assert.equal(response.status, 403, `无 SIMULATION:WRITE 账号应返回 403，实际 ${response.status}`);
  assert.equal(response.json?.converged, undefined, '403 不得返回计算结果');
});
