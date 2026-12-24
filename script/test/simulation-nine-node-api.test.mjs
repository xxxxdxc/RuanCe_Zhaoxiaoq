// S1-03 新增 API 集成测试：直接调用真实 POST /api/simulation/run 验证九节点契约。
// 需要已启动的候选后端（默认 http://localhost:28180，可用 S1_API_BASE 覆盖）。
//
//   node --test script/test/simulation-nine-node-api.test.mjs
//
// 账号默认使用 README 公开的演示账号；可用 S1_API_USER / S1_API_PASSWORD 覆盖。
// 后端不可达时用例整体跳过（t.skip），不能让环境故障伪装成接口失败。
// 这些用例对应 S1-02 SC31（AC01/AC02/AC03）、SC33/SC36 的核心状态码断言。
import assert from 'node:assert/strict';
import { before, test } from 'node:test';

const BASE = (process.env.S1_API_BASE || 'http://localhost:28180').replace(/\/$/, '');
const USER = process.env.S1_API_USER || 'customer@sconnect.org';
const PASSWORD = process.env.S1_API_PASSWORD || 'customer';

const REFERENCE_KV = {
  1: 345.0, 2: 345.0, 3: 345.0, 4: 340.5174, 5: 336.5379,
  6: 346.1645, 7: 340.0475, 8: 343.6839, 9: 330.3793,
};
const REFERENCE_VM_PU = {
  1: 1.0, 2: 1.0, 3: 1.0, 4: 0.987007, 5: 0.975472,
  6: 1.003375, 7: 0.985645, 8: 0.996185, 9: 0.957621,
};

let token = null;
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

before(async () => {
  try {
    const response = await fetch(`${BASE}/api/auth/login`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: USER, password: PASSWORD }),
      signal: AbortSignal.timeout(5000),
    });
    if (!response.ok) {
      skipReason = `登录失败 HTTP ${response.status}（账号/部署配置问题，不是契约结论）`;
      return;
    }
    const body = await response.json();
    token = body.token;
    if (!token) skipReason = '登录响应缺少 token';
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
  assert.ok(new Set(ids).size === 9, '九行必须各有独立 id');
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

test('连续五次真实运行均成功、无追加且每节点电压稳定（SC05 / AC04）', async (t) => {
  if (!requireBackend(t)) return;
  const perBus = new Map();
  const durations = [];
  for (let run = 1; run <= 5; run++) {
    const started = Date.now();
    const response = await call('POST', '/api/simulation/run', { body: { case_id: 'ieee9_wscc' } });
    durations.push(Date.now() - started);
    assert.equal(response.status, 200, `第 ${run} 次运行 HTTP 应为 200，实际 ${response.status}`);
    const body = response.json;
    assert.equal(body.converged, true, `第 ${run} 次应 converged=true`);
    assert.equal(body.case_id, 'ieee9_wscc');
    assert.equal(body.f_hz, 60);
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
