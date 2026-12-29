// S1R-13 新增（QA 冻结，TC-N3/D-05）：九节点原始精度脚注扩展到全节点的浏览器端到端用例。
//
// 判据出处（S1R-12 缺陷语义清单 §4/§6，逐字引用 S1 r2 冻结三件套原文；RED 基线
// feat/s1-delivery-v2 @d254638，页面与 API 数据文件与 07b92baa 逐 blob 等价，QA 已实证）：
//   - SRS §4 显示层精度第 3 条（srs.md:95）：「页面另行保留「后端原始电压（保留返回精度，
//     供核对）」的脚注行为，与既有 Bus 5 一致，扩展到全节点。」
//   - SRS §10 兼容行为（srs.md:187）：「Bus 5 的既有显示行为（2 位 half-up、脚注原始值）
//     保留并扩展。」
//   - §4 主表口径（srs.md:93）+ Q2 冻结（srs.md:199）：主表 9 节点 2 位 half-up 不变；
//     原始值只能以脚注（helper 行）承载，不得改主表为 4 位来"满足"此条。
//
// 缺陷语义（D-05，@d254638）：脚注 helper 行仅承载 check_node（Bus 5）原始值
// （simulation.vue :277-281），其余 8 节点原始值页面无处可查看。
//
// SC29 遗留语义修复：r3 冻结 SC29（script/test/ui/simulation-nine-node.e2e.mjs @bb5b21e）
// 仅断 Bus 5 的 336.5379；本文件以「全部 9 节点逐项可查看原始精度」承载 SRS §4/§10
// 完整语义（含 336.5379），按追加式冻结，不修改任何既有断言。
//
// 运行前提（与 S2-003/S1-016 判定口径一致）：
//   1. 控制台 dev server 在运行（默认 http://localhost:3001，S1_UI_BASE 可覆盖）；
//      RED 判定环境须为 d254638 等价页面源（07b92baa ≡ d254638 逐 blob 等价）；
//   2. 后端核心在运行且能登录演示账号（S1_E2E_USER / S1_E2E_PASSWORD 可覆盖）——
//      仅用于登录与页面路由守卫；/api/simulation/run 全部由本文件 route 夹具应答
//      （判据为页面渲染语义，数据面用冻结参考值，与 S1-016 SC29 夹具口径一致）；
//   3. 有可用的 playwright-core 与本机 Chrome/Chromium：
//        PLAYWRIGHT_CORE_PATH=<包含 node_modules/playwright-core 的目录>
//        S1_CHROME_PATH 指向浏览器可执行文件（默认查找系统 Chrome/Edge）。
//
// 运行：
//   PLAYWRIGHT_CORE_PATH=<目录> S1_UI_BASE=http://localhost:<port> \
//     node --test --test-reporter=tap script/test/ui/simulation-nine-node-footnote.e2e.mjs
//
// 环境未就绪时整体 t.skip（环境故障不是 RED，不得伪装成契约失败；单列登记）。
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { createRequire } from 'node:module';
import { after, before, test } from 'node:test';
import { fileURLToPath } from 'node:url';

const REPO_ROOT = fileURLToPath(new URL('../../../', import.meta.url));
const UI_BASE = (process.env.S1_UI_BASE || 'http://localhost:3001').replace(/\/$/, '');
const USER = process.env.S1_E2E_USER || 'tenant@sconnect.org';
const PASSWORD = process.env.S1_E2E_PASSWORD || 'tenant';

const UUID_V4_RE = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

// 冻结参考值（S1-016/S2-003 同源；内核 round(…,4) 4 位小数形态）
const REFERENCE_KV = {
  1: 345.0, 2: 345.0, 3: 345.0, 4: 340.5174, 5: 336.5379,
  6: 346.1645, 7: 340.0475, 8: 343.6839, 9: 330.3793,
};
const EXPECTED_DISPLAY = {
  1: '345.00', 2: '345.00', 3: '345.00', 4: '340.52', 5: '336.54',
  6: '346.16', 7: '340.05', 8: '343.68', 9: '330.38',
};
// >2 位小数的节点是精度见证（2 位收窄即失配）；345.0 族接受任意原始位宽形态。
const PRECISION_WITNESSES = [4, 5, 6, 7, 8, 9];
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
    'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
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

async function openSimulation(t, { route } = {}) {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    storageState,
  });
  const page = await context.newPage();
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
      if (outcome === 'ready') return { context, page };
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

function routeOnce(body) {
  let routed = false;
  return async (route) => {
    if (routed) {
      await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(body) });
      return;
    }
    routed = true;
    await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify(body) });
  };
}

function runButton(page) {
  return page.getByRole('button', { name: /运行仿真|重新运行|再次运行/ }).first();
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
    throw new Error(`等待"计算完成"超时；页面文本: ${body}`);
  }
}

async function expectNineNodeTable(page) {
  const table = page.locator('[data-testid="nine-node-table"]');
  try {
    await table.first().waitFor({ state: 'visible', timeout: 5_000 });
  } catch {
    throw new Error('九节点结果表缺失：页面未出现 [data-testid="nine-node-table"]');
  }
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

/**
 * 脚注区文本 = 预览区文本去掉主表文本后的剩余部分。
 * 载体规则（§4.3）：原始值由脚注（helper 行）承载——断言作用在主表之外的文本上，
 * 不锁定具体 DOM 类名（修复可在脚注区内重构，语义不受实现形态绑定）。
 */
async function footnoteTextOutsideTable(page) {
  const previewText = (await page.locator('#simulation-preview').innerText()).replace(/\s+/g, ' ');
  const tableText = (await page.locator('[data-testid="nine-node-table"]').innerText()).replace(/\s+/g, ' ');
  return previewText.replace(tableText, ' ');
}

// ---------------------------------------------------------------------------
// TC-N3/D-05：脚注区呈现全部 9 节点的接口原始精度（SRS §4 第 3 条 / §10）
// ---------------------------------------------------------------------------
test('TC-N3/D-05：脚注区呈现全部 9 节点的接口原始精度（与 buses[].voltage_kv 逐项相等，主表之外可查看）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { page } = await openSimulation(t, { route: routeOnce(fullResponse()) });
  await runButton(page).click({ timeout: 15_000 });
  await waitForComplete(page);

  const footnote = await footnoteTextOutsideTable(page);

  // 载体存在：脚注区须声明「后端原始电压 … 保留返回精度，供核对」行为（§4 第 3 条原文语义）。
  assert.match(footnote, /后端原始电压/, '脚注区应保留「后端原始电压（保留返回精度，供核对）」行为');
  assert.match(footnote, /保留返回精度/, '脚注区应声明保留返回精度供核对');

  // 全 9 节点逐项可查看：每个节点的接口原始值（逐项等于 buses[].voltage_kv）都出现在脚注区。
  const missing = [];
  for (const bus of BUSES) {
    const expected = String(bus.voltage_kv);
    const ok = expected.includes('.')
      ? footnote.includes(expected)
      : new RegExp(`(^|[^0-9.])${expected}($|[^0-9]|\\.0+($|[^0-9]))`).test(footnote);
    if (!ok) missing.push(`Bus ${bus.id}（接口原始值 ${expected}）`);
  }
  assert.deepEqual(
    missing,
    [],
    `脚注区必须呈现全部 9 节点的接口原始精度（SRS §4「扩展到全节点」/§10「保留并扩展」；`
      + `RED 基线 @d254638 脚注仅承载 check_node/Bus 5）。缺失: ${missing.join('、')}`,
  );

  // 精度见证：>2 位小数的节点必须以接口原始位宽（4 位）呈现，而非主表口径的 2 位收窄。
  const narrowed = [];
  for (const id of PRECISION_WITNESSES) {
    const raw = String(REFERENCE_KV[id]);
    const twoDec = EXPECTED_DISPLAY[id];
    if (!footnote.includes(raw)) {
      narrowed.push(`Bus ${id}: 未见原始值 ${raw}（仅见 2 位收窄形态 ${twoDec} 也算未满足）`);
    }
  }
  assert.deepEqual(
    narrowed,
    [],
    `脚注区原始值必须保留接口返回精度（4 位小数形态），不得按主表口径收窄。缺失: ${narrowed.join('、')}`,
  );

  // 运行标识承载（AUD-10/AUD-11 页面面）：夹具 run_id 为 UUID v4，页面应展示。
  const runId = (await page.locator('[data-testid="run-id"]').innerText().catch(() => '')).trim();
  assert.match(runId, UUID_V4_RE, `页面 run_id 必须是 UUID v4，实际 "${runId}"`);
});

// ---------------------------------------------------------------------------
// TC-N3/主表守卫（Q2 冻结 + SC29 既有判据）：主表 9 行保持 2 位 half-up 不动
// ---------------------------------------------------------------------------
test('TC-N3/主表守卫：主表 9 行保持 2 位 half-up（Q2 冻结不动；脚注扩展不得改主表为 4 位）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { page } = await openSimulation(t, { route: routeOnce(fullResponse()) });
  await runButton(page).click({ timeout: 15_000 });
  await waitForComplete(page);

  const rows = await expectNineNodeTable(page);
  assert.deepEqual(
    rows.map((row) => row.id),
    [1, 2, 3, 4, 5, 6, 7, 8, 9],
    '主表默认应按编号 1→9 显示',
  );
  for (const row of rows) {
    assert.equal(row.voltage, EXPECTED_DISPLAY[row.id], `主表 Bus ${row.id} 显示电压（2 位 half-up，Q2 冻结）`);
    assert.equal(row.unit, 'kV', `主表 Bus ${row.id} 单位`);
  }
});
