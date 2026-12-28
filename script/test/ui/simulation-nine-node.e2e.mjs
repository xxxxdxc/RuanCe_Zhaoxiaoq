// S1-005 新增：九节点电压结果展示 + 运行标识/收敛证据的浏览器端到端用例（S1 r2）。
//
// r2 修订（QA，t_b99a1fac S1-016）：SC29 用例最后一条断言「旧 Bus 5 原始精度
// 336.5379 应保留供核对」在 r1（test_sha 0e4e581）中把查找范围限定在
// #simulation-preview .result-grid，而原始精度文本由基线即有的 helper 行
// （#simulation-preview .helper「后端原始电压：…（保留返回精度，供核对）」）
// 承载，是 .result-grid 的兄弟节点——r1 断言对基线与候选 DOM 均不可满足，
// 属测试缺陷（定位器范围错误），已在 S1-016 复测中登记并按修订流程出新
// test_sha；仅放宽该条断言的查找范围到整个预览区，其余断言与全部用例零修改。
// 见 sprints/S1/runs/S1-016/。
//
// 运行前提：
//   1. 控制台 dev server 在运行（默认 http://localhost:3001，S1_UI_BASE 可覆盖）；
//   2. 后端核心在运行且能登录演示账号（S1_E2E_USER / S1_E2E_PASSWORD 可覆盖）；
//   3. 有可用的 playwright-core 与本机 Chrome/Chromium：
//        npm i playwright-core
//        或 PLAYWRIGHT_CORE_PATH=<包含 node_modules/playwright-core 的目录>
//        S1_CHROME_PATH 指向浏览器可执行文件（默认查找系统 Chrome）。
//
// 运行：
//   node --test script/test/ui/simulation-nine-node.e2e.mjs
//
// 约定（供实现对齐，详见 S1-005 测试计划）：
//   - 状态区沿用 role="status"（待运行/计算中/计算完成/运行失败），错误区 role="alert"；
//   - 九节点表：[data-testid="nine-node-table"]，每行 [data-testid="bus-row"][data-bus-id="N"]，
//     电压单元格 [data-testid="bus-voltage"]（两位小数纯数字），单位 [data-testid="bus-unit"]（kV）；
//   - 运行标识与收敛证据：[data-testid="run-id"]（UUID v4 小写）、[data-testid="case-id"]、
//     [data-testid="convergence"]（"已收敛"）、[data-testid="solver"]（含 pandapower 版本）、
//     [data-testid="algorithm"]（"nr"）、[data-testid="elapsed-ms"]（整数毫秒）；
//   - 失败区分：未收敛（converged=false）→ role="alert" 文本含「未收敛」；
//     5xx/坏输出 → role="alert" 文本含「服务异常」；两者不得互混。
// 真实登录只在 before 里执行一次；除首个用例走真实后端外，其余用 page.route 只替换
// 本次 /api/simulation/run 响应（模拟夹具，均先展示一次成功结果再验证场景）。
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { createRequire } from 'node:module';
import { after, before, test } from 'node:test';
import { fileURLToPath } from 'node:url';

const REPO_ROOT = fileURLToPath(new URL('../../../', import.meta.url));
const UI_BASE = (process.env.S1_UI_BASE || 'http://localhost:3001').replace(/\/$/, '');
const USER = process.env.S1_E2E_USER || 'customer@sconnect.org';
const PASSWORD = process.env.S1_E2E_PASSWORD || 'customer';

const UUID_V4_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

const REFERENCE_KV = {
  1: 345.0, 2: 345.0, 3: 345.0, 4: 340.5174, 5: 336.5379,
  6: 346.1645, 7: 340.0475, 8: 343.6839, 9: 330.3793,
};
const EXPECTED_DISPLAY = {
  1: '345.00', 2: '345.00', 3: '345.00', 4: '340.52', 5: '336.54',
  6: '346.16', 7: '340.05', 8: '343.68', 9: '330.38',
};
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

function fullResponse() {
  return {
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
  };
}

function changed(fn) {
  const response = fullResponse();
  fn(response);
  return response;
}

function loadPlaywright() {
  const req = createRequire(import.meta.url);
  try {
    return req('playwright-core');
  } catch {
    // fall through to configured search dirs
  }
  for (const base of [process.env.PLAYWRIGHT_CORE_PATH, process.env.S1_UITEST_DIR].filter(Boolean)) {
    try {
      return req(req.resolve('playwright-core', { paths: [base] }));
    } catch {
      // try next
    }
  }
  return null;
}

function chromePath() {
  if (process.env.S1_CHROME_PATH) return process.env.S1_CHROME_PATH;
  const candidates = [
    'C:/Program Files/Google/Chrome/Application/chrome.exe',
    'C:/Program Files (x86)/Google/Chrome/Application/chrome.exe',
    'C:/Program Files/Microsoft/Edge/Application/msedge.exe',
  ];
  return candidates.find((candidate) => fs.existsSync(candidate));
}

const playwright = loadPlaywright();
const missingDependency = playwright
  ? null
  : '缺少 playwright-core（设置 PLAYWRIGHT_CORE_PATH 或 npm i playwright-core）';

let browser;
let storageState;
let envFailure = missingDependency;

async function login(page) {
  await page.goto(`${UI_BASE}/auth/login`, { waitUntil: 'domcontentloaded', timeout: 60_000 });
  const user = page.locator('input[name="username"]');
  await user.waitFor({ state: 'visible', timeout: 60_000 });
  await user.fill(USER);
  await page.locator('input[name="password"]').fill(PASSWORD);
  const submit = page.locator('button[type="submit"]:visible').filter({ hasText: '登录' }).first();
  if ((await submit.count()) > 0) {
    await submit.click({ timeout: 15_000 }).catch(async () => {
      await page.locator('input[name="password"]').press('Enter');
    });
  } else {
    await page.locator('input[name="password"]').press('Enter');
  }
  await page.waitForFunction(() => !location.pathname.startsWith('/auth/login'), undefined, {
    timeout: 60_000,
  });
}

before(async () => {
  if (missingDependency) return;
  try {
    const context = await browser_launch_and_login();
    storageState = await context.storageState();
    await context.close();
  } catch (error) {
    envFailure = `环境未就绪（不计为用例失败）: ${error.message.split('\n')[0]}`;
    await browser?.close().catch(() => {});
    browser = undefined;
  }
});

async function browser_launch_and_login() {
  browser = await playwright.chromium.launch({
    executablePath: chromePath(),
    headless: true,
  });
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
  });
  const page = await context.newPage();
  await login(page);
  return context;
}

after(async () => {
  await browser?.close().catch(() => {});
});

function skipIfUnavailable(t) {
  if (!envFailure) return false;
  t.skip(envFailure);
  return true;
}

function routeSequence(specs) {
  let index = 0;
  return async (route) => {
    const i = index++;
    const spec = typeof specs === 'function' ? specs(i) : specs[Math.min(i, specs.length - 1)];
    if (spec.delayMs) await new Promise((resolve) => setTimeout(resolve, spec.delayMs));
    if (spec.abort) {
      await route.abort(spec.abort === true ? 'failed' : spec.abort);
      return;
    }
    const body = spec.raw !== undefined ? spec.raw : JSON.stringify(spec.body);
    await route.fulfill({ status: spec.status ?? 200, contentType: 'application/json', body });
  };
}

async function openSimulation(t, { route } = {}) {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    storageState,
  });
  const page = await context.newPage();
  const requests = [];
  page.on('request', (request) => {
    if (request.method() !== 'POST') return;
    const pathname = new URL(request.url()).pathname;
    if (pathname === '/api/simulation/run') requests.push(request);
  });
  const responses = [];
  page.on('response', (response) => {
    if (new URL(response.url()).pathname !== '/api/simulation/run') return;
    const entry = { status: response.status(), body: null, bodyReady: false };
    responses.push(entry);
    response.json()
      .then((body) => { entry.body = body; })
      .catch(() => { /* malformed body is a test case */ })
      .finally(() => { entry.bodyReady = true; });
  });
  t.after?.(async () => { await context.close().catch(() => {}); });
  if (route) await page.route('**/api/simulation/run', route);

  let lastProblem = '';
  for (let attempt = 1; attempt <= 3; attempt++) {
    try {
      await page.goto(`${UI_BASE}/simulation/run`, { waitUntil: 'domcontentloaded', timeout: 60_000 });
      const outcome = await Promise.race([
        page.locator('#simulation-preview').waitFor({ state: 'visible', timeout: 30_000 }).then(() => 'ready'),
        page.waitForURL((url) => url.pathname.startsWith('/403'), { timeout: 30_000 }).then(() => '403'),
      ]).catch(() => 'timeout');
      if (outcome === 'ready') {
        return { context, page, requests, responses };
      }
      lastProblem = outcome === '403'
        ? '被重定向到 /403（allowedPermissions 查询超时的权限降级）'
        : '等待 #simulation-preview 超时';
    } catch (error) {
      lastProblem = error.message.split('\n')[0];
    }
    if (attempt < 3) await page.waitForTimeout(500);
  }
  await context.close().catch(() => {});
  throw new Error(`无法打开仿真页面（重试 3 次后仍失败）: ${lastProblem}；当前地址 ${page.url()}`);
}

async function until(check, timeout = 5_000, stepMs = 50) {
  const deadline = Date.now() + timeout;
  while (Date.now() < deadline) {
    const value = await check();
    if (value) return value;
    await new Promise((resolve) => setTimeout(resolve, stepMs));
  }
  return null;
}

function runButton(page) {
  return page.getByRole('button', { name: /运行仿真|重新运行|再次运行/ }).first();
}

async function clickRun(page) {
  await runButton(page).click({ timeout: 15_000 });
}

async function waitForComplete(page, timeout = 60_000) {
  try {
    await page.waitForFunction(
      () => (document.querySelector('[role="status"]')?.textContent || '').includes('计算完成'),
      undefined,
      { timeout },
    );
  } catch {
    const body = (await page.locator('body').innerText().catch(() => '')).replace(/\s+/g, ' ').slice(0, 400);
    throw new Error(`等待“计算完成”超时；页面文本: ${body}`);
  }
}

async function waitForFailure(page, timeout = 20_000) {
  try {
    await page.waitForFunction(() => {
      const status = document.querySelector('[role="status"]')?.textContent || '';
      const alerts = [...document.querySelectorAll('[role="alert"]')].map((el) => el.textContent || '').join(' ');
      return /失败|异常|不完整|错误/.test(status) || /失败|异常|不完整|错误|不存在|未收敛|超时/.test(alerts);
    }, undefined, { timeout });
  } catch {
    const status = await page.locator('[role="status"]').innerText().catch(() => '');
    throw new Error(`等待失败状态超时；当前状态: ${status}`);
  }
  const status = await page.locator('[role="status"]').innerText().catch(() => '');
  assert.ok(!/计算完成/.test(status), `失败响应不得显示“计算完成”，实际状态: ${status}`);
}

async function expectNineNodeTable(page) {
  const table = page.locator('[data-testid="nine-node-table"]');
  try {
    await table.first().waitFor({ state: 'visible', timeout: 5_000 });
  } catch {
    throw new Error(
      '九节点结果表缺失：页面未出现 [data-testid="nine-node-table"]（S1 r2 SC-01 要求的基线失败原因）',
    );
  }
  assert.equal(await table.count(), 1, '九节点结果表应唯一');
  const rows = page.locator('[data-testid="bus-row"]');
  const count = await rows.count();
  assert.equal(count, 9, `九节点结果表应有 9 行，实际 ${count} 行`);
  const list = [];
  for (let i = 0; i < count; i++) {
    const row = rows.nth(i);
    const id = Number(await row.getAttribute('data-bus-id'));
    const voltage = (await row.locator('[data-testid="bus-voltage"]').innerText()).trim();
    const unit = (await row.locator('[data-testid="bus-unit"]').innerText()).trim();
    list.push({ id, voltage, unit });
  }
  return list;
}

function assertReferenceRows(rows, expectedKv = EXPECTED_DISPLAY) {
  assert.deepEqual(rows.map((row) => row.id), [1, 2, 3, 4, 5, 6, 7, 8, 9], '默认应按编号 1→9 显示');
  for (const row of rows) {
    assert.equal(row.voltage, expectedKv[row.id], `Bus ${row.id} 显示电压`);
    assert.equal(row.unit, 'kV', `Bus ${row.id} 单位`);
  }
}

async function expectRunIdAndMetadata(page) {
  const runId = (await page.locator('[data-testid="run-id"]').innerText().catch(() => '')).trim();
  assert.ok(runId.length > 0, '页面必须展示本次 run_id（缺失 [data-testid="run-id"]）');
  assert.match(runId, UUID_V4_RE, `页面 run_id 必须是 UUID v4 小写，实际 "${runId}"`);

  const caseId = (await page.locator('[data-testid="case-id"]').innerText().catch(() => '')).trim();
  assert.equal(caseId, 'ieee9_wscc', '页面必须展示 case_id');

  const convergence = (await page.locator('[data-testid="convergence"]').innerText().catch(() => '')).trim();
  assert.match(convergence, /已收敛|converged/i, `收敛状态应为已收敛，实际 "${convergence}"`);

  const solver = (await page.locator('[data-testid="solver"]').innerText().catch(() => '')).trim();
  assert.match(solver, /pandapower\s*3\.5\.6/, `求解器版本应含 pandapower 3.5.6，实际 "${solver}"`);

  const algorithm = (await page.locator('[data-testid="algorithm"]').innerText().catch(() => '')).trim();
  assert.equal(algorithm, 'nr', `算法应为 nr，实际 "${algorithm}"`);

  const elapsedMs = (await page.locator('[data-testid="elapsed-ms"]').innerText().catch(() => '')).trim();
  assert.match(elapsedMs, /^\d+$/, `elapsed_ms 必须是整数毫秒，实际 "${elapsedMs}"`);
}

async function assertNoResultShown(page) {
  assert.equal(
    await page.locator('[data-testid="bus-row"]').count(),
    0,
    '失败/不完整结果不得保留九节点表行',
  );
  assert.equal(
    await page.locator('#simulation-preview .result-grid').count(),
    0,
    '失败后不得保留旧 Bus 5 结果',
  );
  const alertText = (await page.locator('[role="alert"]').allInnerTexts()).join(' ').trim();
  assert.ok(alertText.length > 0, '失败后应给出可读错误提示（role="alert"）');
  const status = await page.locator('[role="status"]').innerText();
  assert.ok(!/计算完成/.test(status), `失败后状态不得为计算完成: ${status}`);
}

async function waitRowVoltage(page, id, expected) {
  const deadline = Date.now() + 5_000;
  let actual = null;
  while (Date.now() < deadline) {
    actual = await page
      .locator(`[data-testid="bus-row"][data-bus-id="${id}"] [data-testid="bus-voltage"]`)
      .innerText()
      .catch(() => null);
    if (actual !== null && actual.trim() === expected) return;
    await new Promise((resolve) => setTimeout(resolve, 100));
  }
  assert.equal(actual?.trim(), expected, `Bus ${id} 显示电压`);
}

// ---------------------------------------------------------------------------
// SC29 / SC01：真实后端运行 + 真实页面，失败原因只能是缺少九节点展示
// ---------------------------------------------------------------------------
test('SC29/SC01/AC01/AC02/AC03：真实运行在页面展示完整九节点表并与 Bus 5 一致', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { context, page, requests, responses } = await openSimulation(t);
  try {
    await clickRun(page);
    await waitForComplete(page);

    assert.equal(requests.length, 1, '一次点击只能发出一次真实计算请求');
    const response = await until(
      () => (responses.length === 1 && responses[0].bodyReady ? responses[0] : null),
      5_000,
    );
    assert.ok(response, `应收到一次解析完成的 /api/simulation/run 响应，实际 ${responses.length}`);
    assert.equal(response.status, 200, `真实接口 HTTP 状态应为 200，实际 ${response.status}`);
    assert.equal(response.body?.case_id, 'ieee9_wscc');
    assert.equal(response.body?.f_hz, 60);
    assert.equal(response.body?.converged, true);
    assert.equal(response.body?.buses?.length, 9, '真实接口应返回 9 条 buses（证明失败不是接口缺数据）');
    assert.equal(response.body?.buses?.find((bus) => bus.id === 5)?.voltage_kv, 336.5379);

    const rows = await expectNineNodeTable(page);
    assertReferenceRows(rows);

    // 原有 Bus 5 结果区域保留并与表格同值。
    const legacy = page.locator('#simulation-preview .result-grid');
    await legacy.waitFor({ state: 'visible', timeout: 5_000 });
    const legacyText = (await legacy.innerText()).replace(/\s+/g, ' ');
    assert.match(legacyText, /Bus\s*5/, '旧 Bus 5 查询区域应保留 Bus 5');
    assert.match(legacyText, /336\.54/, '旧 Bus 5 查询区域显示 336.54');
    // r2：原始精度由基线即有的 helper 行（.result-grid 的兄弟节点）承载，
    // r1 把本断言限定在 .result-grid 内，对任何版本的 DOM 都不可满足
    // （测试缺陷，见文件头修订说明）。改为在整个预览区断言原始精度保留。
    const previewText = (await page.locator('#simulation-preview').innerText()).replace(/\s+/g, ' ');
    assert.match(previewText, /336\.5379/, '页面保留接口原始精度 336.5379 供核对（基线 helper 行为保持）');
  } finally {
    await context.close();
  }
});

test('PBI-004/AC01：页面展示本次 run_id（UUID v4）与收敛证据元数据', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { context, page } = await openSimulation(t, {
    route: routeSequence([{ body: fullResponse() }]),
  });
  try {
    await clickRun(page);
    await waitForComplete(page);
    await expectNineNodeTable(page);
    await expectRunIdAndMetadata(page);
  } finally {
    await context.close();
  }
});

test('SC04：接口 buses 乱序返回时页面仍按编号 1→9 显示', async (t) => {
  if (skipIfUnavailable(t)) return;
  const order = [9, 2, 5, 1, 8, 3, 7, 4, 6];
  const disordered = fullResponse();
  disordered.buses = order.map((id) => ({ ...BUSES.find((bus) => bus.id === id) }));
  const { context, page } = await openSimulation(t, { route: routeSequence([{ body: disordered }]) });
  try {
    await clickRun(page);
    await waitForComplete(page);
    const rows = await expectNineNodeTable(page);
    assertReferenceRows(rows, EXPECTED_DISPLAY);
    const legacyText = (await page.locator('#simulation-preview .result-grid').innerText()).replace(/\s+/g, ' ');
    assert.match(legacyText, /336\.54/, 'Bus 5 不按数组下标读取，仍取 id=5 的值');
  } finally {
    await context.close();
  }
});

// ---------------------------------------------------------------------------
// SC09 ~ SC13：坏响应不得成为成功结果（每次先成功一次，再返回坏响应）
// ---------------------------------------------------------------------------
const BAD_RESPONSES = [
  ['SC09-01 缺 Bus 1', () => { const r = fullResponse(); r.buses = r.buses.filter((b) => b.id !== 1); return { body: r }; }],
  ['SC09-02 缺 Bus 5', () => { const r = fullResponse(); r.buses = r.buses.filter((b) => b.id !== 5); return { body: r }; }],
  ['SC09-03 缺 Bus 9', () => { const r = fullResponse(); r.buses = r.buses.filter((b) => b.id !== 9); return { body: r }; }],
  ['SC09-04 buses 缺失', () => { const r = fullResponse(); delete r.buses; return { body: r }; }],
  ['SC09-05 buses 为 null', () => ({ body: changed((r) => { r.buses = null; }) })],
  ['SC10-01 重复 id 4 且缺 5', () => { const r = fullResponse(); r.buses[4] = { ...r.buses[3] }; return { body: r }; }],
  ['SC10-02 id=0 越界', () => ({ body: changed((r) => { r.buses[8].id = 0; }) })],
  ['SC10-03 id=10 越界', () => ({ body: changed((r) => { r.buses[8].id = 10; }) })],
  ['SC11-01 电压 null', () => ({ body: changed((r) => { r.buses[4].voltage_kv = null; }) })],
  ['SC11-02 电压缺失', () => ({ body: changed((r) => { delete r.buses[4].voltage_kv; }) })],
  ['SC11-03 电压为字符串', () => ({ body: changed((r) => { r.buses[4].voltage_kv = '336.5379'; }) })],
  ['SC11-04 电压为 0', () => ({ body: changed((r) => { r.buses[4].voltage_kv = 0; }) })],
  ['SC11-05 电压为负数', () => ({ body: changed((r) => { r.buses[4].voltage_kv = -1; }) })],
  ['SC11-06 破损 JSON 响应', () => ({ raw: '{"case_id":"ieee9_wscc","buses":[' })],
  ['SC12-01 case_id 为 other_case', () => ({ body: changed((r) => { r.case_id = 'other_case'; }) })],
  ['SC12-02 缺 case_id', () => ({ body: changed((r) => { delete r.case_id; }) })],
  ['SC12-03 converged 为字符串 "true"', () => ({ body: changed((r) => { r.converged = 'true'; }) })],
  ['SC12-04 f_hz 为 50', () => ({ body: changed((r) => { r.f_hz = 50.0; }) })],
  ['SC13-02 check_node.voltage_kv 与 Bus 5 不同', () => ({ body: changed((r) => { r.check_node.voltage_kv = 340.5174; }) })],
  ['SC13-03 check_node.bus_id 为 4', () => ({ body: changed((r) => { r.check_node = { bus_id: 4, voltage_kv: 340.5174, vm_pu: 0.987007, unit: 'kV' }; }) })],
  ['SC13-04 check_node.unit 为 V', () => ({ body: changed((r) => { r.check_node.unit = 'V'; }) })],
  ['SC13-05 buses 行 unit 为 V', () => ({ body: changed((r) => { r.buses[4].unit = 'V'; }) })],
  ['SC06-01 电压错位（Bus 5↔9 互换）', () => {
    const r = fullResponse();
    const v5 = r.buses[4].voltage_kv;
    r.buses[4].voltage_kv = r.buses[8].voltage_kv;
    r.buses[8].voltage_kv = v5;
    return { body: r };
  }],
];

test('SC09-SC13：坏响应被拒绝，旧九节点表与旧 Bus 5 清空（参数化）', async (t) => {
  if (skipIfUnavailable(t)) return;
  for (const [name, makeSpec] of BAD_RESPONSES) {
    await t.test(name, async (st) => {
      const { context, page, requests } = await openSimulation(st, {
        route: routeSequence([{ body: fullResponse() }, makeSpec()]),
      });
      try {
        await clickRun(page);
        await waitForComplete(page);
        const rows = await expectNineNodeTable(page);
        assert.equal(rows.length, 9, '前置成功应有 9 行');

        await clickRun(page);
        await waitForFailure(page);
        await assertNoResultShown(page);
        assert.equal(requests.length, 2, '两次运行各发一次请求');
      } finally {
        await context.close();
      }
    });
  }
});

// ---------------------------------------------------------------------------
// SC03 / SC10：未收敛（计算未收敛）与服务异常（后端服务异常）可区分，且不展示旧结果
// ---------------------------------------------------------------------------
test('SC03/SC10：未收敛与服务异常文案可区分，均不展示旧结果（PBI-004/AC02）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const cases = [
    ['未收敛（200 converged=false）', {
      body: changed((r) => { r.converged = false; r.error = 'power flow did not converge'; }),
    }, /未收敛/, /服务异常/],
    ['服务异常（HTTP 500）', { status: 500, body: { error: 'kernel failed' } }, /服务异常/, /未收敛/],
    ['网络中断', { abort: true }, /服务异常/, /未收敛/],
  ];
  for (const [name, failureSpec, expectMatch, expectNotMatch] of cases) {
    await t.test(name, async (st) => {
      const { context, page } = await openSimulation(st, {
        route: routeSequence([{ body: fullResponse() }, failureSpec]),
      });
      try {
        await clickRun(page);
        await waitForComplete(page);
        assert.equal((await expectNineNodeTable(page)).length, 9, '前置成功应有 9 行');

        await clickRun(page);
        await waitForFailure(page);
        await assertNoResultShown(page);
        const alertText = (await page.locator('[role="alert"]').allInnerTexts()).join(' ');
        assert.match(alertText, expectMatch, `失败文案应含 "${expectMatch}"，实际: ${alertText}`);
        assert.doesNotMatch(alertText, expectNotMatch, `失败文案不得含 "${expectNotMatch}"，实际: ${alertText}`);
      } finally {
        await context.close();
      }
    });
  }
});

// ---------------------------------------------------------------------------
// SC26：两位小数与十进制四舍五入边界
// ---------------------------------------------------------------------------
test('SC26：两位小数舍入边界逐项正确（336.5350→336.54，不截断、不丢尾零）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const cases = [
    [336.5379, '336.54'],
    [336.5349, '336.53'],
    [336.535, '336.54'],
    [345.0, '345.00'],
    [340.51, '340.51'],
  ];
  const { context, page } = await openSimulation(t, {
    route: routeSequence(cases.map(([value]) => ({
      body: changed((r) => {
        r.buses[4].voltage_kv = value;
        r.check_node.voltage_kv = value;
      }),
    }))),
  });
  try {
    for (const [value, expected] of cases) {
      await clickRun(page);
      await waitForComplete(page);
      const rows = await expectNineNodeTable(page);
      assert.equal(rows.length, 9);
      await waitRowVoltage(page, 5, expected);
      t.diagnostic(`电压 ${value} → 显示 ${expected} kV`);
    }
  } finally {
    await context.close();
  }
});
