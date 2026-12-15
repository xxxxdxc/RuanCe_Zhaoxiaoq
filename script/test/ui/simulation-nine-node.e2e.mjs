// S1-03 新增：九节点电压结果展示的浏览器端到端用例（S1-02 AC01~AC08 / 多 SC）。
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
// 约定（供 S1-04 实现对齐，详见 S1-03 测试计划）：
//   - 状态区沿用 role="status"（待运行/计算中/计算完成/运行失败），错误区 role="alert"；
//   - 九节点表：[data-testid="nine-node-table"]，每行 [data-testid="bus-row"][data-bus-id="N"]，
//     电压单元格 [data-testid="bus-voltage"]（两位小数纯数字），单位 [data-testid="bus-unit"]（kV）；
//   - 排序按钮：[data-testid="sort-id-asc" | "sort-id-desc" | "sort-voltage-asc" | "sort-voltage-desc"]；
//   - 前端总耗时（P1）：[data-testid="elapsed"]，文本或 aria-label 含“前端/耗时”，数值两位小数秒。
// 真实登录只在 before 里执行一次；除 SC29/SC01 用例走真实后端外，其余用 page.route 只替换
// 本次 /api/simulation/run 响应（ENV-M，模拟夹具，均先展示一次成功结果再验证场景）。
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { createRequire } from 'node:module';
import { after, before, test } from 'node:test';
import { fileURLToPath } from 'node:url';

const REPO_ROOT = fileURLToPath(new URL('../../../', import.meta.url));
const UI_BASE = (process.env.S1_UI_BASE || 'http://localhost:3001').replace(/\/$/, '');
const USER = process.env.S1_E2E_USER || 'customer@sconnect.org';
const PASSWORD = process.env.S1_E2E_PASSWORD || 'customer';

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
    case_id: 'ieee9_wscc',
    f_hz: 60.0,
    converged: true,
    check_node: { bus_id: 5, voltage_kv: 336.5379, vm_pu: 0.975472, unit: 'kV' },
    buses: BUSES.map((bus) => ({ ...bus })),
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

  // The baseline frontend treats a >5s allowedPermissions lookup as "no
  // simulation permission" and routes to /403; retry transient permission
  // timeouts instead of reporting them as a product failure.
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
      '九节点结果表缺失：页面未出现 [data-testid="nine-node-table"]（S1-02 SC29 要求的基线失败原因）',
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

async function rowIds(page) {
  return page.locator('[data-testid="bus-row"]').evaluateAll((rows) =>
    rows.map((row) => Number(row.getAttribute('data-bus-id'))),
  );
}

async function expectOrder(page, expected, label) {
  try {
    await page.waitForFunction(
      (ids) => {
        const actual = [...document.querySelectorAll('[data-testid="bus-row"]')]
          .map((row) => Number(row.getAttribute('data-bus-id')));
        return actual.length === ids.length && actual.every((id, index) => id === ids[index]);
      },
      expected,
      { timeout: 5_000 },
    );
  } catch {
    assert.deepEqual(await rowIds(page), expected, `${label} 排序结果`);
  }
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
// SC29 / SC01 / SC02 / SC03：真实后端运行 + 真实页面，失败原因只能是缺少九节点展示
// ---------------------------------------------------------------------------
test('SC29/SC01/AC01/AC02：真实运行在页面展示完整九节点表并与 Bus 5 一致', async (t) => {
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
    assert.match(legacyText, /336\.5379/, '旧 Bus 5 原始精度 336.5379 应保留供核对');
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

test('SC06：等待期间重复点击/键盘提交不启动第二次计算，也不追加结果', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { context, page, requests } = await openSimulation(t, {
    route: routeSequence([{ delayMs: 600, body: fullResponse() }]),
  });
  try {
    await clickRun(page);
    await page.waitForFunction(
      () => /计算中/.test(document.querySelector('[role="status"]')?.textContent || ''),
      undefined,
      { timeout: 10_000 },
    );
    const busyButton = page.locator('button').filter({ hasText: /计算中/ }).first();
    assert.equal(await busyButton.isDisabled(), true, '计算期间运行按钮必须禁用');
    const selectDisabled = await page.locator('#simulation-case').isDisabled().catch(() => false);
    assert.equal(selectDisabled, true, '计算期间算例选择必须禁用');

    for (let i = 0; i < 5; i++) {
      await page.evaluate(() => {
        const buttons = [...document.querySelectorAll('button')]
          .filter((el) => /运行|计算中/.test(el.textContent || ''));
        buttons.forEach((el) => el.click());
      });
      await page.keyboard.press('Enter');
    }

    await waitForComplete(page);
    assert.equal(requests.length, 1, `等待期间连续尝试提交后只应有 1 次计算请求，实际 ${requests.length}`);
    const rows = await expectNineNodeTable(page);
    assertReferenceRows(rows);
  } finally {
    await context.close();
  }
});

// ---------------------------------------------------------------------------
// SC09 ~ SC13：坏响应不得成为成功结果（每次先成功一次，再返回坏响应）
// ---------------------------------------------------------------------------
const BAD_RESPONSES = [
  // SC09 缺项
  ['SC09-01 缺 Bus 1', () => { const r = fullResponse(); r.buses = r.buses.filter((b) => b.id !== 1); return { body: r }; }],
  ['SC09-02 缺 Bus 5', () => { const r = fullResponse(); r.buses = r.buses.filter((b) => b.id !== 5); return { body: r }; }],
  ['SC09-03 缺 Bus 9', () => { const r = fullResponse(); r.buses = r.buses.filter((b) => b.id !== 9); return { body: r }; }],
  ['SC09-04 buses 缺失', () => { const r = fullResponse(); delete r.buses; return { body: r }; }],
  ['SC09-05 buses 为 null', () => ({ body: changed((r) => { r.buses = null; }) })],
  // SC10 重复/越界/类型错误
  ['SC10-01 重复 id 4 且缺 5', () => {
    const r = fullResponse();
    r.buses[4] = { ...r.buses[3] };
    return { body: r };
  }],
  ['SC10-02 id=0 越界', () => ({ body: changed((r) => { r.buses[8].id = 0; }) })],
  ['SC10-03 id=10 越界', () => ({ body: changed((r) => { r.buses[8].id = 10; }) })],
  ['SC10-04 id 为字符串 "5"', () => ({ body: changed((r) => { r.buses[4].id = '5'; }) })],
  ['SC10-05 id 为 null', () => ({ body: changed((r) => { r.buses[4].id = null; }) })],
  // SC11 非法电压
  ['SC11-01 电压 null', () => ({ body: changed((r) => { r.buses[4].voltage_kv = null; }) })],
  ['SC11-02 电压缺失', () => ({ body: changed((r) => { delete r.buses[4].voltage_kv; }) })],
  ['SC11-03 电压为字符串', () => ({ body: changed((r) => { r.buses[4].voltage_kv = '336.5379'; }) })],
  ['SC11-04 电压为 0', () => ({ body: changed((r) => { r.buses[4].voltage_kv = 0; }) })],
  ['SC11-05 电压为负数', () => ({ body: changed((r) => { r.buses[4].voltage_kv = -1; }) })],
  ['SC11-06 破损 JSON 响应', () => ({ raw: '{"case_id":"ieee9_wscc","buses":[' })],
  // SC12 算例/成功标记不匹配
  ['SC12-01 case_id 为 other_case', () => ({ body: changed((r) => { r.case_id = 'other_case'; }) })],
  ['SC12-02 缺 case_id', () => ({ body: changed((r) => { delete r.case_id; }) })],
  ['SC12-03 converged 为字符串 "true"', () => ({ body: changed((r) => { r.converged = 'true'; }) })],
  ['SC12-04 f_hz 为 50', () => ({ body: changed((r) => { r.f_hz = 50.0; }) })],
  // SC13 check_node / 单位不一致
  ['SC13-02 check_node.voltage_kv 与 Bus 5 不同', () => ({
    body: changed((r) => { r.check_node.voltage_kv = 340.5174; }),
  })],
  ['SC13-03 check_node.bus_id 为 4', () => ({
    body: changed((r) => { r.check_node = { bus_id: 4, voltage_kv: 340.5174, vm_pu: 0.987007, unit: 'kV' }; }),
  })],
  ['SC13-04 check_node.unit 为 V', () => ({
    body: changed((r) => { r.check_node.unit = 'V'; }),
  })],
  ['SC13-05 buses 行 unit 为 V', () => ({
    body: changed((r) => { r.buses[4].unit = 'V'; }),
  })],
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
// SC07 / SC08 / SC14：失败清旧结果，失败后新运行可恢复
// ---------------------------------------------------------------------------
const FAILURE_RECOVERY = [
  ['SC07-01 网络中断', { abort: true }],
  ['SC07-02 HTTP 503', { status: 503, body: { error: 'service unavailable' } }],
  ['SC08-01 HTTP 500 计算错误', { status: 500, body: { error: 'kernel failed' } }],
  ['SC08-02 未收敛 converged=false', { body: { case_id: 'ieee9_wscc', f_hz: 60, converged: false, error: '潮流未收敛' } }],
  ['SC08-03 未收敛但附带 buses', {
    body: changed((r) => { r.converged = false; r.error = '潮流未收敛'; }),
  }],
];

test('SC07/SC08/SC14：故障清空旧结果并显示原因，恢复后新结果替换旧状态（参数化）', async (t) => {
  if (skipIfUnavailable(t)) return;
  for (const [name, failureSpec] of FAILURE_RECOVERY) {
    await t.test(name, async (st) => {
      const { context, page, requests } = await openSimulation(st, {
        route: routeSequence([{ body: fullResponse() }, failureSpec, { body: fullResponse() }]),
      });
      try {
        await clickRun(page);
        await waitForComplete(page);
        const firstRows = await expectNineNodeTable(page);
        assert.equal(firstRows.length, 9);

        await clickRun(page);
        await waitForFailure(page);
        await assertNoResultShown(page);

        // 故障撤销后重新运行：仅 9 行、恢复完成状态、无旧结果拼接。
        await clickRun(page);
        await waitForComplete(page);
        const recoveredRows = await expectNineNodeTable(page);
        assertReferenceRows(recoveredRows);
        assert.equal(requests.length, 3);
      } finally {
        await context.close();
      }
    });
  }
});

// ---------------------------------------------------------------------------
// SC18 / SC19 / SC20 / AC07：排序 P1
// ---------------------------------------------------------------------------
function sortableResponse() {
  // 模拟展示夹具：Bus 4/5 的未舍入值只差在第三位小数之后，两位小数都显示 340.51。
  return changed((r) => {
    r.buses[3].voltage_kv = 340.5141;
    r.buses[4].voltage_kv = 340.5111;
    r.check_node.voltage_kv = 340.5111;
  });
}

test('SC18/SC19/SC20/AC07：按编号/电压排序使用原值且整行字段不变、不触发新计算', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { context, page, requests } = await openSimulation(t, {
    route: routeSequence([{ body: sortableResponse() }, { body: fullResponse() }]),
  });
  try {
    await clickRun(page);
    await waitForComplete(page);
    const initial = await expectNineNodeTable(page);
    assert.deepEqual(initial.map((r) => r.id), [1, 2, 3, 4, 5, 6, 7, 8, 9], '默认编号升序');
    assert.equal(initial.find((r) => r.id === 4).voltage, '340.51');
    assert.equal(initial.find((r) => r.id === 5).voltage, '340.51');
    assert.equal(initial.find((r) => r.id === 4).unit, 'kV');
    const snapshot = new Map(initial.map((r) => [r.id, `${r.voltage}|${r.unit}`]));

    const checkSnapshot = async (label) => {
      const rows = await expectNineNodeTable(page);
      const now = new Map(rows.map((r) => [r.id, `${r.voltage}|${r.unit}`]));
      assert.deepEqual([...now.entries()].sort(), [...snapshot.entries()].sort(), `${label} 后整行字段保持不变`);
    };

    await page.locator('[data-testid="sort-id-desc"]').click();
    await expectOrder(page, [9, 8, 7, 6, 5, 4, 3, 2, 1], '编号降序');
    // 每个编号仍显示自己的电压与单位，没有列错位。
    assert.equal((await expectNineNodeTable(page)).find((r) => r.id === 4).voltage, '340.51');

    await page.locator('[data-testid="sort-voltage-asc"]').click();
    // 数值升序：4(340.5141) 排在 5(340.5111) 之后（两者显示都是 340.51），同值 345 按编号 1,2,3。
    await expectOrder(page, [9, 7, 5, 4, 8, 1, 2, 3, 6], '电压升序（原值）');
    await checkSnapshot('电压升序');

    await page.locator('[data-testid="sort-voltage-desc"]').click();
    await expectOrder(page, [6, 1, 2, 3, 8, 4, 5, 7, 9], '电压降序（原值）');
    await checkSnapshot('电压降序');

    await page.locator('[data-testid="sort-id-asc"]').click();
    await expectOrder(page, [1, 2, 3, 4, 5, 6, 7, 8, 9], '编号升序');
    await checkSnapshot('编号升序');

    // 排序改变后 Bus 5 旧查询区域不受影响。
    const legacyText = (await page.locator('#simulation-preview .result-grid').innerText()).replace(/\s+/g, ' ');
    assert.match(legacyText, /Bus\s*5/);
    assert.match(legacyText, /340\.51/);
    assert.equal(requests.length, 1, '排序不得触发新的计算请求');

    // SC20：新一次运行后恢复编号升序，替换整组结果。
    await clickRun(page);
    await waitForComplete(page);
    await expectOrder(page, [1, 2, 3, 4, 5, 6, 7, 8, 9], '新运行后恢复编号升序');
    const refreshed = await expectNineNodeTable(page);
    assertReferenceRows(refreshed);
    assert.equal(requests.length, 2, '新一次运行才发出第二个请求');
  } finally {
    await context.close();
  }
});

test('SC19-02：排序不按两位小数字符串（99 应先于 100）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const fixture = changed((r) => {
    r.buses[3].voltage_kv = 99.0;
    r.buses[4].voltage_kv = 100.0;
    r.check_node.voltage_kv = 100.0;
    r.check_node.vm_pu = 0.975472;
  });
  const { context, page } = await openSimulation(t, { route: routeSequence([{ body: fixture }]) });
  try {
    await clickRun(page);
    await waitForComplete(page);
    await expectNineNodeTable(page);
    await page.locator('[data-testid="sort-voltage-asc"]').click();
    await expectOrder(page, [4, 5, 9, 7, 8, 1, 2, 3, 6], '字符串陷阱电压升序');
  } finally {
    await context.close();
  }
});

// ---------------------------------------------------------------------------
// SC21 / AC08：等待、成功、失败的前端总耗时（P1）
// ---------------------------------------------------------------------------
test('SC21/AC08：显示本次前端总耗时（两位小数秒），终态停止，失败也记录', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { context, page } = await openSimulation(t, {
    route: routeSequence([
      { delayMs: 800, body: fullResponse() },
      { delayMs: 100, body: fullResponse() },
      { delayMs: 100, body: { case_id: 'ieee9_wscc', f_hz: 60, converged: false, error: '潮流未收敛' } },
    ]),
  });
  const elapsed = page.locator('[data-testid="elapsed"]');
  const readElapsed = async () => {
    const text = [await elapsed.innerText().catch(() => ''), await elapsed.getAttribute('aria-label'), await elapsed.getAttribute('title')]
      .filter(Boolean).join(' ');
    assert.ok(/前端/.test(text) && /耗时/.test(text), `耗时应明确标注为前端总耗时，实际: ${text}`);
    const match = text.match(/(\d+\.\d{2})/);
    assert.ok(match, `耗时必须显示两位小数秒，实际: ${text}`);
    return Number(match[1]);
  };
  try {
    await clickRun(page);
    await waitForComplete(page);
    await expectNineNodeTable(page);
    await elapsed.waitFor({ state: 'visible', timeout: 5_000 });
    const first = await readElapsed();
    assert.ok(first >= 0.7 && first < 10, `800ms 延迟的首次耗时应在合理范围，实际 ${first}s`);
    const frozenText = await elapsed.innerText();
    await new Promise((resolve) => setTimeout(resolve, 250));
    assert.equal(await elapsed.innerText(), frozenText, '终态后耗时不得继续增长');

    // 新请求开始后不再沿用旧耗时。
    await clickRun(page);
    await page.waitForFunction(
      () => /计算中/.test(document.querySelector('[role="status"]')?.textContent || ''),
      undefined,
      { timeout: 5_000 },
    );
    await new Promise((resolve) => setTimeout(resolve, 60));
    const duringText = await elapsed.innerText().catch(() => '');
    if (duringText.trim()) {
      const during = Number(duringText.match(/(\d+\.\d{2})/)?.[1] ?? Number.NaN);
      assert.ok(!Number.isNaN(during) && during < first, `等待期不得沿用上次耗时 ${first}s，实际 ${duringText}`);
    }
    await waitForComplete(page);
    const second = await readElapsed();
    assert.ok(second < first && second >= 0, `第二次（100ms 延迟）耗时应小于第一次，实际 ${second}s vs ${first}s`);

    await clickRun(page);
    await waitForFailure(page);
    await elapsed.waitFor({ state: 'visible', timeout: 5_000 });
    const failed = await readElapsed();
    assert.ok(failed >= 0, '失败运行也应记录耗时');
    const alertText = (await page.locator('[role="alert"]').allInnerTexts()).join(' ');
    assert.match(alertText, /潮流未收敛/, '失败原因应可读');
  } finally {
    await context.close();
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
      assert.equal(
        rows.find((row) => row.id === 5).voltage !== undefined,
        true,
      );
      t.diagnostic(`电压 ${value} → 显示 ${expected} kV`);
    }
  } finally {
    await context.close();
  }
});
