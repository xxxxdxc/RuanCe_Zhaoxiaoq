// S1-005 新增自动化用例：九节点电压结果展示 + 运行标识/收敛证据（前端数据/状态层）
// Run from the repository root:
// node --experimental-vm-modules --test script/test/simulation-nine-node.test.mjs
//
// 这些用例针对 S1 r2 的 PBI-001/AC01–05 与 PBI-004/AC01–03：
//   - 成功响应必须把内核返回的 9 条 buses 交给页面（当前基线在解析时丢弃了 buses，仅显示 check_node）；
//   - 成功响应必须透出 UUID v4 的 run_id 与收敛证据元数据（当前基线无 run_id）；
//   - 完整结果为编号 1—9 各一次，电压为有限正数；缺项、重复、越界、非法电压、
//     check_node 与 Bus 5 不一致、run_id 缺失/格式错误等坏响应不得成为成功结果。
// 失败原因若是“基线尚未实现九节点/run_id 能力”，属于预期的新增测试先失败（有效 RED）。
// 本层用桩响应构造边界与异常（模拟，只证明前端解析与状态逻辑，不充当计算正确性证据）。
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { createRequire } from 'node:module';
import path from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';
import vm from 'node:vm';

const root = fileURLToPath(new URL('../../', import.meta.url));
const src = path.join(root, 'deliverable/webconsole/src/apps/console/src');
const require = createRequire(path.join(root, 'deliverable/webconsole/src/package.json'));
const ts = require('typescript');
const vue = require('vue');

async function load(relativePath, imports) {
  const filename = path.join(src, relativePath);
  const source = ts.transpileModule(fs.readFileSync(filename, 'utf8'), {
    compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext },
    fileName: filename,
  }).outputText;
  const context = vm.createContext({ AbortController, console, navigator: { language: 'zh-CN' } });
  const module = new vm.SourceTextModule(source, { context });
  await module.link((specifier) => {
    assert.ok(Object.hasOwn(imports, specifier), `Unexpected import: ${specifier}`);
    const values = imports[specifier];
    return new vm.SyntheticModule(Object.keys(values), function () {
      for (const [key, value] of Object.entries(values)) this.setExport(key, value);
    }, { context });
  });
  await module.evaluate();
  return module.namespace;
}

// S1 r2 独立参考值（四位小数，来自 PYPOWER 5.1.21 参考表 reference_pypower.json，
// SHA-256 e81c9c78a0b1863b5bb0e694426e82a69fa2f1ac7cfd0ba172341f2e3ce0a443）。
const REFERENCE_KV = {
  1: 345.0, 2: 345.0, 3: 345.0, 4: 340.5174, 5: 336.5379,
  6: 346.1645, 7: 340.0475, 8: 343.6839, 9: 330.3793,
};

// UUID v4（RFC 4122）小写，服务端生成。
const UUID_V4_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

const BUSES = [
  { id: 1, vm_pu: 1.0, va_degree: 0.0, voltage_kv: 345.0 },
  { id: 2, vm_pu: 1.0, va_degree: 9.6687, voltage_kv: 345.0 },
  { id: 3, vm_pu: 1.0, va_degree: 4.7711, voltage_kv: 345.0 },
  { id: 4, vm_pu: 0.987007, va_degree: -2.4066, voltage_kv: 340.5174 },
  { id: 5, vm_pu: 0.975472, va_degree: -4.0173, voltage_kv: 336.5379 },
  { id: 6, vm_pu: 1.003375, va_degree: 1.9256, voltage_kv: 346.1645 },
  { id: 7, vm_pu: 0.985645, va_degree: 0.6215, voltage_kv: 340.0475 },
  { id: 8, vm_pu: 0.996185, va_degree: 3.7991, voltage_kv: 343.6839 },
  { id: 9, vm_pu: 0.957621, va_degree: -4.3499, voltage_kv: 330.3793 },
];

// 与基线 simulate.py 的真实成功响应同结构：buses 行没有 unit 字段；
// run_id 为 S1 r2 服务端新增字段（UUID v4）。
const fullResult = () => ({
  run_id: '1b9d6bcd-bbfd-4b2d-9b5d-ab8dfbbd4bed',
  case_id: 'ieee9_wscc',
  f_hz: 60.0,
  converged: true,
  tool: 'pandapower 3.5.6',
  algorithm: 'nr',
  base_mva: 100.0,
  check_node: { bus_id: 5, voltage_kv: 336.5379, vm_pu: 0.975472, unit: 'kV' },
  buses: BUSES.map((bus) => ({ ...bus })),
  elapsed_ms: 62,
});

async function loadApi(response) {
  return load('api/console/simulation.ts', {
    '#/api/generated/client': { apiCall: async () => response },
  });
}

async function runWith(response) {
  const api = await loadApi(response);
  return api.runSimulation('ieee9_wscc');
}

// 一个坏响应不得被当作完整成功交给页面：抛错或返回 converged=false 都算拒绝，
// 但返回“成功结果”一律失败（具体是抛错还是业务失败留给实现选择）。
async function isRefused(response) {
  try {
    const result = await runWith(response);
    return result.converged === false;
  } catch {
    return true;
  }
}

function assertRefused(response, why) {
  return isRefused(response).then((refused) => {
    assert.equal(refused, true, `应拒绝该响应（${why}），但被当作成功结果接受了`);
  });
}

test('成功运行把全部九个节点结果交给页面（AC01/AC02）', async () => {
  const result = await runWith(fullResult());

  assert.equal(result.converged, true);
  assert.ok(Array.isArray(result.buses), '成功结果必须包含 buses 数组');
  assert.equal(result.buses.length, 9);
  const byId = new Map(result.buses.map((bus) => [bus.id, bus]));
  for (const id of [1, 2, 3, 4, 5, 6, 7, 8, 9]) {
    const bus = byId.get(id);
    assert.ok(bus, `缺少 Bus ${id}`);
    assert.equal(bus.voltage_kv, REFERENCE_KV[id], `Bus ${id} 实际电压`);
    assert.equal(typeof bus.vm_pu, 'number', `Bus ${id} 标幺值`);
  }
  // 既有 Bus 5 查询语义保留。
  assert.deepEqual(result.check_node, {
    bus_id: 5,
    voltage_kv: 336.5379,
    unit: 'kV',
  });
  // 展示层自己舍入，数据层保留接口原值（不能提前四舍五入成两位小数）。
  assert.equal(byId.get(5).voltage_kv, 336.5379);
});

test('成功响应必须包含 UUID v4 格式的 run_id（PBI-004/AC01）', async () => {
  const result = await runWith(fullResult());
  assert.ok(typeof result.run_id === 'string' && result.run_id.length > 0, '成功结果必须包含 run_id');
  assert.match(result.run_id, UUID_V4_RE, `run_id 必须是 UUID v4 小写，实际 ${result.run_id}`);
});

test('run_id 缺失或非 UUID v4 格式必须拒绝（PBI-004/AC01）', async () => {
  const noRunId = fullResult();
  delete noRunId.run_id;
  await assertRefused(noRunId, '缺 run_id');

  for (const bad of [
    'not-a-uuid',
    '1b9d6bcd-bbfd-4b2d-9b5d-ab8dfbbd4bed'.toUpperCase(),
    '1b9d6bcd-bbfd-3b2d-9b5d-ab8dfbbd4bed', // 版本位不是 4
    '1b9d6bcd-bbfd-4b2d-9b5d-ab8dfbbd4be', // 长度不足
    12345,
    null,
  ]) {
    const response = fullResult();
    response.run_id = bad;
    await assertRefused(response, `run_id=${String(bad)}`);
  }
});

test('未收敛响应也必须包含 run_id（PBI-004/AC02）', async () => {
  const result = await runWith({
    ...fullResult(),
    converged: false,
    error: 'power flow did not converge',
  });
  assert.equal(result.converged, false);
  assert.equal(result.buses, undefined);
  assert.equal(result.error, 'power flow did not converge');
  assert.ok(typeof result.run_id === 'string' && result.run_id.length > 0, '未收敛响应也必须包含 run_id');
  assert.match(result.run_id, UUID_V4_RE, '未收敛响应的 run_id 必须是 UUID v4');
});

test('接口数组乱序时仍按 id 识别，不依赖数组下标（SC04）', async () => {
  const response = fullResult();
  const order = [9, 2, 5, 1, 8, 3, 7, 4, 6];
  response.buses = order.map((id) => ({ ...BUSES.find((bus) => bus.id === id) }));

  const result = await runWith(response);
  assert.equal(result.converged, true);
  assert.equal(result.buses.length, 9);
  const byId = new Map(result.buses.map((bus) => [bus.id, bus]));
  for (const id of order) {
    assert.equal(byId.get(id).voltage_kv, REFERENCE_KV[id], `乱序响应 Bus ${id}`);
  }
});

test('buses 行没有 unit 字段是合法既有结构，不因此拒绝（SC13-01）', async () => {
  const response = fullResult();
  for (const bus of response.buses) delete bus.unit;

  const result = await runWith(response);
  assert.equal(result.converged, true);
  assert.equal(result.buses.length, 9);
  for (const bus of result.buses) {
    assert.ok(bus.unit === undefined || bus.unit === 'kV', '每行单位只能是未指定或 kV');
  }
});

test('缺项：缺 Bus 1/5/9 或整个 buses 缺失都拒绝（SC09）', async () => {
  for (const missing of [1, 5, 9]) {
    const response = fullResult();
    response.buses = response.buses.filter((bus) => bus.id !== missing);
    await assertRefused(response, `缺 Bus ${missing}`);
  }
  const noBuses = fullResult();
  delete noBuses.buses;
  await assertRefused(noBuses, '缺 buses');
  await assertRefused({ ...fullResult(), buses: null }, 'buses 为 null');
  await assertRefused({ ...fullResult(), buses: {} }, 'buses 不是数组');
});

test('九行但编号重复/越界/类型错误必须拒绝（SC10）', async () => {
  const duplicate = fullResult();
  duplicate.buses[4] = { ...duplicate.buses[3], id: 4 }; // 长度仍 9：缺 5、重复 4
  await assertRefused(duplicate, 'id 4 重复且缺 5');

  for (const badId of [0, 10]) {
    const response = fullResult();
    response.buses[8] = { ...response.buses[8], id: badId };
    await assertRefused(response, `id=${badId} 越界`);
  }
  for (const badId of ['5', null]) {
    const response = fullResult();
    response.buses[4] = { ...response.buses[4], id: badId };
    await assertRefused(response, `id=${String(badId)} 类型错误`);
  }
});

test('非法电压不得被当作成功结果（SC11）', async () => {
  const mutations = [
    ['null', null],
    ['缺失', undefined],
    ['数值字符串', '336.5379'],
    ['0', 0],
    ['负数', -1],
    ['NaN', NaN],
    ['Infinity', Infinity],
    ['-Infinity', -Infinity],
  ];
  for (const [label, value] of mutations) {
    const response = fullResult();
    if (value === undefined) delete response.buses[4].voltage_kv;
    else response.buses[4] = { ...response.buses[4], voltage_kv: value };
    await assertRefused(response, `Bus 5 电压为 ${label}`);
  }
});

test('check_node 必须与 buses 中 Bus 5 一致（SC13）', async () => {
  const mismatch = fullResult();
  mismatch.check_node = { ...mismatch.check_node, voltage_kv: 340.5174 };
  await assertRefused(mismatch, 'check_node.voltage_kv 与 Bus 5 不同');

  const wrongBus = fullResult();
  wrongBus.check_node = {
    bus_id: 4,
    voltage_kv: 340.5174,
    vm_pu: 0.987007,
    unit: 'kV',
  };
  await assertRefused(wrongBus, 'check_node.bus_id=4');

  const wrongUnit = fullResult();
  wrongUnit.check_node = { ...wrongUnit.check_node, unit: 'V' };
  await assertRefused(wrongUnit, 'check_node.unit=V');

  const rowWrongUnit = fullResult();
  rowWrongUnit.buses[4] = { ...rowWrongUnit.buses[4], unit: 'V' };
  await assertRefused(rowWrongUnit, 'buses[4].unit=V');
});

test('成功标记、算例标识和固定 60 Hz 必须严格匹配（SC12）', async () => {
  for (const badCase of ['other_case', '', null]) {
    const response = fullResult();
    response.case_id = badCase;
    await assertRefused(response, `case_id=${String(badCase)}`);
  }
  const noCase = fullResult();
  delete noCase.case_id;
  await assertRefused(noCase, '缺 case_id');

  for (const badConverged of ['true', 1, null]) {
    const response = fullResult();
    response.converged = badConverged;
    await assertRefused(response, `converged=${JSON.stringify(badConverged)} 类型非法`);
  }
  const noConverged = fullResult();
  delete noConverged.converged;
  await assertRefused(noConverged, '缺 converged');

  const wrongFrequency = fullResult();
  wrongFrequency.f_hz = 50.0;
  await assertRefused(wrongFrequency, 'f_hz=50 非固定 60 Hz');
  const noFrequency = fullResult();
  delete noFrequency.f_hz;
  await assertRefused(noFrequency, '缺 f_hz');
});

test('未收敛响应即使附带 buses 也不是成功结果（SC08）', async () => {
  const result = await runWith({
    ...fullResult(),
    converged: false,
    error: 'power flow did not converge',
  });
  assert.equal(result.converged, false);
  assert.equal(result.buses, undefined);
  assert.equal(result.error, 'power flow did not converge');
});

async function setupState(response) {
  const api = await loadApi(response);
  const module = await load('views/preview/use-simulation.ts', { vue });
  const scope = vue.effectScope();
  const state = scope.run(() => module.useSimulation({
    getSessionKey: () => 'engineer-1',
    runCase: (caseId, signal) => api.runSimulation(caseId, signal),
  }));
  return { state, stop: () => scope.stop() };
}

test('页面状态持有九节点结果，坏响应进入错误态而不是成功态（AC05）', async () => {
  const ok = await setupState(fullResult());
  try {
    await ok.state.run('ieee9_wscc');
    assert.equal(ok.state.error.value, null);
    assert.ok(ok.state.result.value, '成功运行后应有结果');
    assert.equal(ok.state.result.value.buses.length, 9);
  } finally { ok.stop(); }

  const bad = fullResult();
  bad.buses = bad.buses.filter((bus) => bus.id !== 9);
  const incomplete = await setupState(bad);
  try {
    await incomplete.state.run('ieee9_wscc');
    assert.equal(incomplete.state.result.value, null, '不完整结果不得显示为成功');
    assert.ok(incomplete.state.error.value, '应给出失败原因');
  } finally { incomplete.stop(); }
});

test('新一次运行替换旧九节点结果而不是追加（AC04）', async () => {
  let response = fullResult();
  const api = {
    async runSimulation() { return response; },
  };
  const module = await load('views/preview/use-simulation.ts', { vue });
  const scope = vue.effectScope();
  const state = scope.run(() => module.useSimulation({
    getSessionKey: () => 'engineer-1',
    runCase: (caseId) => api.runSimulation(caseId),
  }));
  try {
    await state.run('ieee9_wscc');
    assert.equal(state.result.value.buses.length, 9);
    const firstRunId = state.result.value.run_id;
    response = fullResult();
    response.run_id = '6fa459ea-ee8a-4ca4-894e-db77e160355e';
    await state.run('ieee9_wscc');
    assert.equal(state.result.value.buses.length, 9, '第二次运行后仍是 9 行，不能追加成 18 行');
    assert.notEqual(state.result.value.run_id, firstRunId, '两次运行 run_id 必须不同');
  } finally { scope.stop(); }
});

test('失败重跑清除上一次的九节点结果（AC05）', async () => {
  let response = fullResult();
  const module = await load('views/preview/use-simulation.ts', { vue });
  const scope = vue.effectScope();
  const state = scope.run(() => module.useSimulation({
    getSessionKey: () => 'engineer-1',
    runCase: async () => response,
  }));
  try {
    await state.run('ieee9_wscc');
    assert.equal(state.result.value.buses.length, 9);
    response = { converged: false, error: '潮流未收敛' };
    await state.run('ieee9_wscc');
    assert.equal(state.result.value, null);
    assert.equal(state.error.value, '潮流未收敛');
  } finally { scope.stop(); }
});
