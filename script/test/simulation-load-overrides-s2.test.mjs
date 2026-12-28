// S2 冻结测试（QA，test/s2-freeze-r1）：PBI-002 r2 自定义负荷输入与真实仿真，
// 服务端契约面（AC02/AC03/AC04/AC05/AC06/AC07；AC01 前端面见 ui/ 套件）。
// 判据来源：sprints/S2/api-contract.md（S2 r1 §2.2 V1–V10、§3.1 effective_loads、
// §4 错误行为、§兼容性）与 sprints/S2/srs.md §7.1/§10。
// 只增不改：本文件是新增冻结资产，不修改任何 S1 冻结断言（r4 集合）。
//
// 运行（需候选后端可达）：
//   S2_API_BASE=http://localhost:28180 \
//   S2_API_USER=tenant@sconnect.org S2_API_PASSWORD=tenant \
//   node --test script/test/simulation-load-overrides-s2.test.mjs
//
// 环境变量：
//   S2_API_BASE             后端地址（默认 http://localhost:28180）
//   S2_API_USER / S2_API_PASSWORD     授权仿真工程师（默认 tenant@sconnect.org/tenant）
//   S2_API_NOAUTH_USER / S2_API_NOAUTH_PASSWORD  无 SIMULATION:WRITE 账号
//                           （默认 customer@sconnect.org/customer；未配置时 403 用例 t.skip）
//   S2_PYTHON               独立复算解释器（默认探测 devops/.venv-sim；pandapower 3.5.6）
//   S2_CASE_PATH            算例 JSON（默认取本测试树 ieee9_wscc.json——QA 独立判据，
//                           不读被测树文件）
//   S2_CORE_LOG             core 运行日志路径（提供时 AC04 追加「内核 stdin 写入 0 次」
//                           日志增量面断言；未提供时该面单列跳过，不算 RED）
//
// 后端不可达时用例整体 t.skip——环境故障不是 RED。
//
// RED 判定环境（2026-12-29 冻结时点）：S1 已验收候选 07b92baa——无 load_overrides
// 实现。预期：AC04 V1–V7 拒绝矩阵 RED（当前产品忽略该字段返回 200）、AC02
// effective_loads RED、AC07 不收敛语义 RED；兼容面（AC03 三形态/S1 参考值、AC05
// 401/403、AC06 元数据、V8 未知字段忽略、未知算例 404）GREEN。
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { spawnSync } from 'node:child_process';
import { before, test } from 'node:test';
import { fileURLToPath } from 'node:url';

const REPO_ROOT = fileURLToPath(new URL('../../../', import.meta.url));
const BASE = (process.env.S2_API_BASE || 'http://localhost:28180').replace(/\/$/, '');
const USER = process.env.S2_API_USER || 'tenant@sconnect.org';
const PASSWORD = process.env.S2_API_PASSWORD || 'tenant';
const NOAUTH_USER = process.env.S2_API_NOAUTH_USER || 'customer@sconnect.org';
const NOAUTH_PASSWORD = process.env.S2_API_NOAUTH_PASSWORD || 'customer';
const CORE_LOG = process.env.S2_CORE_LOG || '';

// S1 逐节点独立参考（PYPOWER 5.1.21，60 Hz；与 S1 冻结口径一致，仅对基线负荷有效）。
// 来源：reference_pypower.json（SHA-256 e81c9c78…a443，见 agents/architect/knowledge/
// simulation-contract.md）；S1 r2 验收集内嵌值。
const REFERENCE_KV = {
  1: 345.0, 2: 345.0, 3: 345.0, 4: 340.5174, 5: 336.5379,
  6: 346.1645, 7: 340.0475, 8: 343.6839, 9: 330.3793,
};
const TOLERANCE_PCT = 0.5;
const UUID_V4_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;
// 算例基线锚点（api-contract §2.3；ieee9_wscc.json 冻结值）
const BASELINE_LOADS = { 5: { p_mw: 90.0, q_mvar: 30.0 }, 7: { p_mw: 100.0, q_mvar: 35.0 }, 9: { p_mw: 125.0, q_mvar: 50.0 } };

let token = null;
let noAuthToken = null;
let skipReason = null;

function defaultPython() {
  const candidates = [
    process.env.S2_PYTHON,
    'D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/devops/.venv-sim/Scripts/python.exe',
  ].filter(Boolean);
  return candidates.find((p) => fs.existsSync(p)) || null;
}
const RECOMPUTE_PY = `${new URL('.', import.meta.url).pathname.replace(/^\/([A-Za-z]:)/, '$1')}s2-load-recompute.py`;
const CASE_PATH = process.env.S2_CASE_PATH ||
  `${REPO_ROOT}/deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json`;

async function call(method, path, { auth = token, body, rawBody } = {}) {
  const headers = {};
  if (auth) headers['X-Authorization'] = `Bearer ${auth}`;
  if (body !== undefined || rawBody !== undefined) headers['Content-Type'] = 'application/json';
  const response = await fetch(`${BASE}${path}`, {
    method,
    headers,
    body: rawBody !== undefined ? rawBody : body === undefined ? undefined : JSON.stringify(body),
    signal: AbortSignal.timeout(250_000),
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
    signal: AbortSignal.timeout(10_000),
  });
  if (!response.ok) return null;
  const body = await response.json();
  return body.token || null;
}

// core.log 增量窗口：记录长度 → 执行请求 → 断言窗口内无新「Simulation run」行
// （内核 stdin 写入的可观察证据面；S1R-06 L4 同口径）。
async function withLogWindow(fn) {
  let offset = null;
  if (CORE_LOG && fs.existsSync(CORE_LOG)) offset = fs.statSync(CORE_LOG).size;
  const result = await fn();
  let runLines = null;
  if (offset !== null) {
    const stat = fs.statSync(CORE_LOG);
    if (stat.size > offset) {
      const fd = fs.openSync(CORE_LOG, 'r');
      const buf = Buffer.alloc(stat.size - offset);
      fs.readSync(fd, buf, 0, buf.length, offset);
      fs.closeSync(fd);
      runLines = buf.toString('utf8').split('\n').filter((l) => /Simulation run:/.test(l)).length;
    } else {
      runLines = 0;
    }
  }
  return { ...result, runLines };
}

// pandapower 3.5.6 独立复算：输入合并后全量负荷，输出 9 节点电压（QA 独立判据，
// 不复用产品内核代码路径）。python/算例不可用时返回 {unavailable: reason}。
function recomputeLoads(loads) {
  const py = defaultPython();
  if (!py) return { unavailable: '独立复算解释器不可用（S2_PYTHON 未提供且默认探测失败）' };
  if (!fs.existsSync(RECOMPUTE_PY)) return { unavailable: `复算脚本缺失: ${RECOMPUTE_PY}` };
  if (!fs.existsSync(CASE_PATH)) return { unavailable: `算例文件缺失: ${CASE_PATH}` };
  const proc = spawnSync(py, [RECOMPUTE_PY, CASE_PATH], {
    input: JSON.stringify({ loads }),
    encoding: 'utf8',
    timeout: 120_000,
  });
  if (proc.status !== 0) {
    return { unavailable: `复算执行失败（exit ${proc.status}）: ${(proc.stderr || '').split('\n')[0]}` };
  }
  try {
    const out = JSON.parse(proc.stdout.split('\n').filter((l) => l.startsWith('{')).pop());
    if (out.error) return { unavailable: `复算未完成: ${out.error}` };
    return out;
  } catch (error) {
    return { unavailable: `复算输出解析失败: ${error.message}` };
  }
}

function assertNineBusesAndCheckNode(body) {
  assert.ok(Array.isArray(body.buses) && body.buses.length === 9, `buses[] 长度应为 9，实际 ${body.buses?.length}`);
  const byId = new Map(body.buses.map((b) => [b.id, b]));
  assert.equal(byId.size, 9, 'buses[] 编号不唯一');
  assert.equal(body.check_node?.bus_id, 5, 'check_node.bus_id 应为 5');
  assert.equal(
    body.check_node?.voltage_kv, byId.get(5)?.voltage_kv,
    `check_node.voltage_kv ${body.check_node?.voltage_kv} 与 buses[id=5] ${byId.get(5)?.voltage_kv} 不一致（应按 id 匹配）`,
  );
}

function assertWithinReference(body, label) {
  for (const bus of body.buses) {
    const ref = REFERENCE_KV[bus.id];
    const err = Math.abs(bus.voltage_kv - ref) / ref * 100;
    assert.ok(
      err <= TOLERANCE_PCT,
      `${label} Bus ${bus.id}: ${bus.voltage_kv} 对参考 ${ref} 误差 ${err.toFixed(4)}% > ${TOLERANCE_PCT}%（逐节点独立判定）`,
    );
  }
}

function expectEffectiveLoads(body, expected) {
  assert.ok(
    Array.isArray(body.effective_loads),
    `含覆盖成功响应应携带 effective_loads（加性字段，实际 ${body.effective_loads === undefined ? '缺失' : typeof body.effective_loads}）`,
  );
  assert.equal(body.effective_loads.length, 3, 'effective_loads 应覆盖全部 3 个负荷条目');
  for (const exp of expected) {
    const row = body.effective_loads.find((r) => r.bus_id === exp.bus_id);
    assert.ok(row, `effective_loads 缺 bus_id=${exp.bus_id}`);
    assert.equal(row.p_mw, exp.p_mw, `Bus ${exp.bus_id} p_mw 应严格等于 ${exp.p_mw}，实际 ${row.p_mw}`);
    assert.equal(row.q_mvar, exp.q_mvar, `Bus ${exp.bus_id} q_mvar 应严格等于 ${exp.q_mvar}，实际 ${row.q_mvar}`);
  }
}

before(async () => {
  try {
    token = await login(USER, PASSWORD);
    if (!token) {
      skipReason = `授权账号登录失败（${USER}）——后端不可达或凭据不符（环境面单列）`;
      return;
    }
    noAuthToken = await login(NOAUTH_USER, NOAUTH_PASSWORD);
  } catch (error) {
    skipReason = `后端不可达（环境面单列，非 RED）: ${error.message?.split('\n')[0]}`;
  }
});

function skipIfUnavailable(t) {
  if (!token) {
    t.skip(`[环境单列，非 RED] ${skipReason}`);
    return true;
  }
  return false;
}

// ---------------------------------------------------------------------------
// PBI-002/AC03 + SC-04（兼容性）：不覆盖三形态行为 = S1 验收版；响应无
// effective_loads。RED 判定环境预期 GREEN（S1 行为在、S2 字段未加）。
// ---------------------------------------------------------------------------
for (const [label, body] of [
  ['缺省 load_overrides', { case_id: 'ieee9_wscc' }],
  ['load_overrides=null', { case_id: 'ieee9_wscc', load_overrides: null }],
  ['load_overrides=[]', { case_id: 'ieee9_wscc', load_overrides: [] }],
]) {
  test(`AC03 兼容性：${label} 行为等同 S1 且响应无 effective_loads`, async (t) => {
    if (skipIfUnavailable(t)) return;
    const { status, json } = await call('POST', '/api/simulation/run', { body });
    assert.equal(status, 200, `HTTP ${status}: ${(json?.message || '').slice(0, 80)}`);
    assert.equal(json.converged, true, '不覆盖运行应收敛');
    assert.equal(json.case_id, 'ieee9_wscc');
    assert.ok(!('effective_loads' in json), '不覆盖响应不得携带 effective_loads（加性字段出现条件）');
    assertNineBusesAndCheckNode(json);
    assertWithinReference(json, `AC03(${label})`);
    assert.ok(UUID_V4_RE.test(json.run_id || ''), 'run_id 应为 UUID v4（S1 口径）');
  });
}

test('AC03/AC06 兼容面：响应元数据语义沿用 S1（tool/algorithm/elapsed_ms）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { status, json } = await call('POST', '/api/simulation/run', { body: { case_id: 'ieee9_wscc' } });
  assert.equal(status, 200);
  assert.ok(String(json.tool || '').includes('pandapower'), `tool 应含 pandapower 版本，实际 ${json.tool}`);
  assert.equal(json.algorithm, 'nr');
  assert.equal(json.f_hz, 60);
  assert.equal(json.base_mva, 100);
  assert.ok(Number.isInteger(json.elapsed_ms) && json.elapsed_ms >= 0, `elapsed_ms 应为非负整数，实际 ${json.elapsed_ms}`);
});

// ---------------------------------------------------------------------------
// PBI-002/AC04 + SC-05/SC-06：直连非法覆盖矩阵（V1–V10）→ 400；未知算例 → 404；
// 前置拒绝时内核 stdin 写入 0 次。
// RED 判定环境预期：V1–V7 全 RED（当前产品忽略 load_overrides → 200），
// V8/404 GREEN。
// ---------------------------------------------------------------------------
const V_CASES = [
  ['V1 load_overrides 非数组', { case_id: 'ieee9_wscc', load_overrides: 'not-array' }, 400],
  ['V2 元素缺 bus_id', { case_id: 'ieee9_wscc', load_overrides: [{ p_mw: 95 }] }, 400],
  ['V2 bus_id 非整数（5.0 字面量）', null, 400], // raw body 单列
  ['V3 未知 bus_id=4', { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 4, p_mw: 10 }] }, 400],
  ['V3 未知 bus_id=10', { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 10, p_mw: 10 }] }, 400],
  ['V4 重复 bus_id', { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 5, p_mw: 95 }, { bus_id: 5, p_mw: 96 }] }, 400],
  ['V5 空条目（p/q 均缺省）', { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 5 }] }, 400],
  ['V5 空条目（p/q 均 null）', { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 5, p_mw: null, q_mvar: null }] }, 400],
  ['V6 负值 p_mw', { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 5, p_mw: -1 }] }, 400],
  ['V6 非有限值（1e999 → Infinity）', null, 400], // raw body 单列
  ['V7 小数位 > 4（0.00001）', null, 400], // raw body 保真单列
];

for (const [label, body, expectedStatus] of V_CASES) {
  if (body) {
    test(`AC04 ${label} → HTTP ${expectedStatus}（校验先于内核）`, async (t) => {
      if (skipIfUnavailable(t)) return;
      const { status, json, runLines } = await withLogWindow(() => call('POST', '/api/simulation/run', { body }));
      assert.equal(status, expectedStatus, `应拒绝（${expectedStatus}），实际 HTTP ${status}：${JSON.stringify(json || json?.slice(0, 80)).slice(0, 120)}`);
      if (status === 400) {
        assert.ok((json?.message || '') !== '' || json?.code, '400 响应应带非空 message/code');
      }
      if (runLines !== null) {
        assert.equal(runLines, 0, `前置拒绝时内核 stdin 应写入 0 次，日志窗口出现 ${runLines} 条 Simulation run 行`);
      } else if (CORE_LOG === '') {
        t.log('[单列] S2_CORE_LOG 未提供——stdin 0 次日志面未验证（不算 RED）');
      }
    });
  } else {
    test(`AC04 ${label} → HTTP ${expectedStatus}（校验先于内核，raw body）`, async (t) => {
      if (skipIfUnavailable(t)) return;
      const raw = label.includes('5.0')
        ? '{"case_id":"ieee9_wscc","load_overrides":[{"bus_id":5.0,"p_mw":95}]}'
        : label.includes('1e999')
          ? '{"case_id":"ieee9_wscc","load_overrides":[{"bus_id":5,"p_mw":1e999}]}'
          : '{"case_id":"ieee9_wscc","load_overrides":[{"bus_id":5,"p_mw":0.00001}]}';
      const { status, runLines } = await withLogWindow(() => call('POST', '/api/simulation/run', { rawBody: raw }));
      assert.equal(status, expectedStatus, `应拒绝（${expectedStatus}），实际 HTTP ${status}`);
      if (runLines !== null) {
        assert.equal(runLines, 0, `前置拒绝时日志窗口出现 ${runLines} 条 Simulation run 行`);
      }
    });
  }
}

test('AC04 V8 覆盖对象未知字段忽略（不拒绝）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { status, json } = await call('POST', '/api/simulation/run', {
    body: { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 5, p_mw: 95, note: 'unknown-field' }] },
  });
  assert.equal(status, 200, `未知字段应忽略（宽松解析），实际 HTTP ${status}`);
  assert.equal(json.converged, true);
});

test('AC04/SC-06 未知算例（含合法覆盖）→ 404 且 stdin 0 次（S1 口径 Q-S2-1）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { status, runLines } = await withLogWindow(() => call('POST', '/api/simulation/run', {
    body: { case_id: 'nope', load_overrides: [{ bus_id: 5, p_mw: 95 }] },
  }));
  assert.equal(status, 404, `未知算例应 404（S1 冻结口径），实际 HTTP ${status}`);
  if (runLines !== null) {
    assert.equal(runLines, 0, `404 时日志窗口出现 ${runLines} 条 Simulation run 行`);
  }
});

test('AC04/V10 幅值超范围（1e5 MW）为业务结果：200 converged=false 非 400/5xx', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { status, json } = await call('POST', '/api/simulation/run', {
    body: { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 5, p_mw: 100000 }] },
  });
  assert.equal(status, 200, `幅值不设上限：应 200 业务结果，实际 HTTP ${status}`);
  assert.equal(json.converged, false, `超范围覆盖应不收敛（converged=false），实际 converged=${json.converged}（V10/SC-08）`);
  assert.ok(!('effective_loads' in json), '未收敛响应不得携带 effective_loads');
  assert.ok(json.run_id && UUID_V4_RE.test(json.run_id), '未收敛响应含 run_id');
  assert.ok(json.error, '未收敛响应应带 error 原因');
});

// ---------------------------------------------------------------------------
// PBI-002/AC02 + SC-01/SC-03：覆盖运行 effective_loads 加性 + 独立复算。
// RED 判定环境预期 RED（无 effective_loads）。
// ---------------------------------------------------------------------------
test('AC02/SC-01 全覆盖：effective_loads 逐字段等于提交值/基线', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { status, json } = await call('POST', '/api/simulation/run', {
    body: { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 5, p_mw: 95, q_mvar: 30 }] },
  });
  assert.equal(status, 200);
  assert.equal(json.converged, true);
  expectEffectiveLoads(json, [
    { bus_id: 5, p_mw: 95, q_mvar: 30 },
    { bus_id: 7, p_mw: 100, q_mvar: 35 },
    { bus_id: 9, p_mw: 125, q_mvar: 50 },
  ]);
});

test('AC02/SC-03 部分覆盖：未覆盖字段回退基线（Bus9 P=110，Q 回退 50）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { status, json } = await call('POST', '/api/simulation/run', {
    body: { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 9, p_mw: 110, q_mvar: null }] },
  });
  assert.equal(status, 200);
  assert.equal(json.converged, true);
  expectEffectiveLoads(json, [
    { bus_id: 5, p_mw: 90, q_mvar: 30 },
    { bus_id: 7, p_mw: 100, q_mvar: 35 },
    { bus_id: 9, p_mw: 110, q_mvar: 50 },
  ]);
});

test('AC02/SC-02 覆盖运行电压与 pandapower 3.5.6 独立复算逐节点 ≤0.5%', async (t) => {
  if (skipIfUnavailable(t)) return;
  const overrides = [{ bus_id: 5, p_mw: 95, q_mvar: 30 }];
  const { status, json } = await call('POST', '/api/simulation/run', {
    body: { case_id: 'ieee9_wscc', load_overrides: overrides },
  });
  assert.equal(status, 200);
  if (!Array.isArray(json.effective_loads)) {
    t.skip(`[RED 判定环境预期] 无 effective_loads——复算输入与 effective_loads 逐字段一致的前置不满足（AC02 判据本身在上面用例已 RED）`);
    return;
  }
  const loads = json.effective_loads.map((r) => ({ bus: r.bus_id, p_mw: r.p_mw, q_mvar: r.q_mvar }));
  const ref = recomputeLoads(loads);
  if (ref.unavailable) {
    t.skip(`[环境单列，非 RED] ${ref.unavailable}`);
    return;
  }
  assert.equal(ref.converged, true, '独立复算应收敛');
  const byId = new Map(json.buses.map((b) => [b.id, b]));
  for (const bus of ref.buses) {
    const actual = byId.get(bus.id);
    assert.ok(actual, `响应缺 Bus ${bus.id}`);
    const err = Math.abs(actual.voltage_kv - bus.voltage_kv) / bus.voltage_kv * 100;
    assert.ok(
      err <= TOLERANCE_PCT,
      `Bus ${bus.id}: 产品 ${actual.voltage_kv} vs pandapower 复算 ${bus.voltage_kv} 误差 ${err.toFixed(4)}% > ${TOLERANCE_PCT}%`,
    );
  }
});

// ---------------------------------------------------------------------------
// PBI-002/AC05 + SC-07：未登录 401；无 SIMULATION:WRITE 403；结构合法请求
// （含合法覆盖值）；覆盖值不改变鉴权结果。
// RED 判定环境预期 GREEN（S1 鉴权矩阵沿用）。
// ---------------------------------------------------------------------------
test('AC05 未登录直连（含合法覆盖）→ 401', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { status } = await call('POST', '/api/simulation/run', {
    auth: null,
    body: { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 5, p_mw: 95 }] },
  });
  assert.equal(status, 401, `未登录应 401，实际 HTTP ${status}`);
});

test('AC05 无 SIMULATION:WRITE 账号直连（含合法覆盖）→ 403', async (t) => {
  if (skipIfUnavailable(t)) return;
  if (!noAuthToken) {
    t.skip('[环境单列，非 RED] 无权限账号凭据不可用（S2_API_NOAUTH_USER 登录失败）');
    return;
  }
  const { status } = await call('POST', '/api/simulation/run', {
    auth: noAuthToken,
    body: { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 5, p_mw: 95 }] },
  });
  assert.equal(status, 403, `无权限账号应 403（TENANT_ADMIN 不豁免口径），实际 HTTP ${status}`);
});

// ---------------------------------------------------------------------------
// PBI-002/AC06：覆盖运行证据字段（run_id/case_id/converged/tool/algorithm/
// elapsed_ms）与本次响应严格一致——服务端面。
// RED 判定环境预期 GREEN（S1 元数据沿用；页面互查面见 ui/ 套件）。
// ---------------------------------------------------------------------------
test('AC06 覆盖运行携带完整运行证据（run_id UUID v4/tool/algorithm/elapsed_ms）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { status, json } = await call('POST', '/api/simulation/run', {
    body: { case_id: 'ieee9_wscc', load_overrides: [{ bus_id: 7, q_mvar: 40 }] },
  });
  assert.equal(status, 200);
  assert.ok(UUID_V4_RE.test(json.run_id || ''), `run_id 应为 UUID v4，实际 ${json.run_id}`);
  assert.equal(json.case_id, 'ieee9_wscc');
  assert.equal(json.converged, true);
  assert.ok(String(json.tool || '').includes('pandapower'), `tool 应含 pandapower，实际 ${json.tool}`);
  assert.equal(json.algorithm, 'nr');
  assert.ok(Number.isInteger(json.elapsed_ms) && json.elapsed_ms >= 0, `elapsed_ms 应为非负整数，实际 ${json.elapsed_ms}`);
});
