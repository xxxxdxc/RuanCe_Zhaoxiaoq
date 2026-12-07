// Run from the repository root:
// node --experimental-vm-modules --test script/test/simulation-ui.test.mjs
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
  const context = vm.createContext({ AbortController, console });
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

const goodResult = () => ({
  case_id: 'ieee9_wscc', converged: true,
  check_node: { bus_id: 5, voltage_kv: 336.5379, unit: 'kV' },
});

test('shared API runtime forwards the per-call timeout without duplicating the API prefix', async () => {
  let recorded;
  const client = await load('api/generated/client.ts', {
    '#/api/request': { requestClient: { request: async (...args) => { recorded = args; return goodResult(); } } },
  });
  await client.apiCall('post', '/api/simulation/run', {
    body: { case_id: 'ieee9_wscc' }, timeout: 250_000, skipErrorHandler: true,
  });
  assert.equal(recorded[0], '/simulation/run');
  assert.equal(recorded[1].method, 'POST');
  assert.equal(recorded[1].timeout, 250_000);
  assert.equal(recorded[1].skipErrorHandler, true);
});

test('API sends only the selected case through the shared authenticated client', async () => {
  let recorded;
  const api = await load('api/console/simulation.ts', {
    '#/api/generated/client': { apiCall: async (...args) => { recorded = args; return goodResult(); } },
  });
  const signal = new AbortController().signal;
  const result = await api.runSimulation('ieee9_wscc', signal);
  assert.equal(recorded[0], 'post');
  assert.equal(recorded[1], '/api/simulation/run');
  assert.equal(JSON.stringify(recorded[2].body), '{"case_id":"ieee9_wscc"}');
  assert.equal(recorded[2].signal, signal);
  assert.equal(recorded[2].timeout, 250_000);
  assert.equal(recorded[2].skipErrorHandler, true);
  assert.equal(result.check_node.voltage_kv, 336.5379);
});

test('API rejects malformed, mismatched, and non-finite success data', async () => {
  for (const response of [
    null,
    { ...goodResult(), case_id: 'another_case' },
    { ...goodResult(), check_node: { bus_id: 5, voltage_kv: NaN, unit: 'kV' } },
    { ...goodResult(), check_node: { bus_id: 0, voltage_kv: 336, unit: 'kV' } },
    { ...goodResult(), check_node: { bus_id: 5, voltage_kv: 336, unit: 'V' } },
    { converged: true },
  ]) {
    const api = await load('api/console/simulation.ts', {
      '#/api/generated/client': { apiCall: async () => response },
    });
    await assert.rejects(api.runSimulation('ieee9_wscc'), /返回/);
  }
});

test('unconverged results remain calculation failures, not invented success values', async () => {
  const api = await load('api/console/simulation.ts', {
    '#/api/generated/client': { apiCall: async () => ({ converged: false, error: '未收敛' }) },
  });
  const result = await api.runSimulation('ieee9_wscc');
  assert.equal(result.converged, false);
  assert.equal(result.error, '未收敛');
  assert.equal(result.check_node, undefined);
});

async function setup(runCase, loggedIn = true) {
  const session = vue.ref(loggedIn ? 'user-1' : '');
  const module = await load('views/preview/use-simulation.ts', { vue });
  const scope = vue.effectScope();
  const state = scope.run(() => module.useSimulation({
    getSessionKey: () => session.value,
    runCase,
  }));
  return { state, session, stop: () => scope.stop() };
}

test('no session means no API call', async () => {
  let calls = 0;
  const { state, stop } = await setup(async () => { calls++; return goodResult(); }, false);
  try {
    await state.run('ieee9_wscc');
    assert.equal(calls, 0);
    assert.match(state.error.value, /登录/);
    assert.equal(state.result.value, null);
  } finally { stop(); }
});

test('while running, repeated clicks do not launch a second request', async () => {
  let finish;
  let calls = 0;
  const { state, stop } = await setup(() => { calls++; return new Promise(resolve => { finish = resolve; }); });
  try {
    const pending = state.run('ieee9_wscc');
    assert.equal(state.running.value, true);
    await state.run('ieee9_wscc');
    assert.equal(calls, 1);
    finish(goodResult());
    await pending;
    assert.equal(state.running.value, false);
    assert.equal(state.result.value.check_node.voltage_kv, 336.5379);
  } finally { stop(); }
});

test('a failed rerun clears the previous voltage and reports the cause', async () => {
  let next = goodResult();
  const { state, stop } = await setup(async () => next);
  try {
    await state.run('ieee9_wscc');
    next = { converged: false, error: '潮流未收敛' };
    await state.run('ieee9_wscc');
    assert.equal(state.result.value, null);
    assert.equal(state.error.value, '潮流未收敛');
  } finally { stop(); }
});

test('403, 401, 404, 5xx, timeout and network failures have distinct explanations', async () => {
  for (const [failure, expected] of [
    [{ response: { status: 403 } }, /仿真权限/],
    [{ response: { status: 401 } }, /登录/],
    [{ response: { status: 404 } }, /接口或算例不存在/],
    [{ response: { status: 500 } }, /后端服务异常/],
    [{ code: 'ECONNABORTED' }, /超时/],
    [{ code: 'ERR_NETWORK' }, /网络/],
  ]) {
    const { state, stop } = await setup(async () => { throw failure; });
    try {
      await state.run('ieee9_wscc');
      assert.match(state.error.value, expected);
      assert.equal(state.result.value, null);
      assert.equal(state.running.value, false);
    } finally { stop(); }
  }
});

test('switching accounts cancels and ignores a late response', async () => {
  let finish;
  let requestSignal;
  const { state, session, stop } = await setup((_caseId, signal) => {
    requestSignal = signal;
    return new Promise(resolve => { finish = resolve; });
  });
  try {
    const pending = state.run('ieee9_wscc');
    session.value = 'user-2';
    assert.equal(requestSignal.aborted, true);
    finish(goodResult());
    await pending;
    assert.equal(state.result.value, null);
    assert.equal(state.running.value, false);
  } finally { stop(); }
});

test('leaving the page aborts a request and ignores its late result', async () => {
  let finish;
  let signal;
  const { state, stop } = await setup((_caseId, requestSignal) => {
    signal = requestSignal;
    return new Promise(resolve => { finish = resolve; });
  });
  const pending = state.run('ieee9_wscc');
  stop();
  assert.equal(signal.aborted, true);
  finish(goodResult());
  await pending;
  assert.equal(state.result.value, null);
});
