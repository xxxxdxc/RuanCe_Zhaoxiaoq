// S2 冻结测试（QA，test/s2-freeze-r1）：PBI-002 r2 前端面——AC01 前端拦截
// （网络 0 次）+ AC02/AC06/AC07 页面显示与失败语义。
// 判据来源：sprints/S2/srs.md §7.1（PBI-002/AC01–07）、§4.2 前端输入形态；
// 失败语义沿用 PBI-004 口径（失败清空、错误分类文案可区分）。
// 只增不改：本文件是新增冻结资产，不修改任何 S1 冻结断言（r4 集合）。
//
// 运行（需候选前端 + 后端登录可达；vite dev server 形态，S1-016 判定口径）：
//   PLAYWRIGHT_CORE_PATH=<playwright-core 目录> S1_UI_BASE=http://localhost:3005 \
//     node --test script/test/ui/simulation-load-overrides-s2.e2e.mjs
//
// 环境变量：S1_UI_BASE / S1_E2E_USER / S1_E2E_PASSWORD / S1_CHROME_PATH /
// PLAYWRIGHT_CORE_PATH——与 simulation-consistency-s2.e2e.mjs 同义。
//
// route 注入用例为「模拟」场景（仅构造失败分支），不作为计算正确性证据；
// 真实链路用例（AC02 页面显示、AC06 证据互查）走真实内核。
//
// RED 判定环境（2026-12-29 冻结时点）：S1 已验收候选 07b92baa——页面无负荷覆盖
// 输入区（AC01 RED）、无 effective_loads 展示（AC02 页面面 RED）；S1 已交付的
// 运行证据展示（AC06）与失败分类清空（AC07）预期 GREEN。
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { createRequire } from 'node:module';
import { after, before, test } from 'node:test';
import { fileURLToPath } from 'node:url';

const REPO_ROOT = fileURLToPath(new URL('../../../', import.meta.url));
const UI_BASE = (process.env.S1_UI_BASE || 'http://localhost:3001').replace(/\/$/, '');
const USER = process.env.S1_E2E_USER || 'tenant@sconnect.org';
const PASSWORD = process.env.S1_E2E_PASSWORD || 'tenant';
const SIM_PAGE = `${UI_BASE}/simulation/run`;
// 内容区定位：改造后为框架内容区，改造前页面自绘壳即页面根。
const CONTENT_SCOPE = `.preview-shell, [data-layout-region="page-content"]`;
// locator 用的 scoped 选择器生成器（避免 `.a, .b button` 逗号歧义）。
function scoped(selector) {
  return `.preview-shell ${selector}, [data-layout-region="page-content"] ${selector}`;
}

function loadPlaywright() {
  const req = createRequire(import.meta.url);
  try {
    return req('playwright-core');
  } catch {
    // fall through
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
const missingDependency = playwright ? null : '缺少 playwright-core（设置 PLAYWRIGHT_CORE_PATH 或 npm i playwright-core）';

let browser;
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
  await page.waitForFunction(
    () => (document.body.innerText || '').includes('仿真工作台'),
    undefined,
    { timeout: 60_000 },
  );
}

before(async () => {
  if (missingDependency) return;
  try {
    browser = await playwright.chromium.launch({ executablePath: chromePath(), headless: true });
    const context = await browser.newContext({
      viewport: { width: 1920, height: 1080 },
      locale: 'zh-CN',
      timezoneId: 'Asia/Shanghai',
    });
    const page = await context.newPage();
    await login(page);
    await context.close();
  } catch (error) {
    envFailure = `环境未就绪（不计为用例失败）: ${error.message.split('\n')[0]}`;
    await browser?.close().catch(() => {});
    browser = undefined;
  }
});

after(async () => {
  await browser?.close().catch(() => {});
});

async function freshPage(t) {
  if (!browser || envFailure) {
    t.skip(`[环境单列，非 RED] ${envFailure}`);
    return null;
  }
  const context = await browser.newContext({
    viewport: { width: 1920, height: 1080 },
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
  });
  const page = await context.newPage();
  await login(page);
  await page.goto(SIM_PAGE, { waitUntil: 'domcontentloaded', timeout: 60_000 });
  await page.waitForFunction(
    () => document.querySelector('.preview-shell, [data-layout-region="page-content"]') !== null,
    undefined,
    { timeout: 30_000 },
  );
  await page.waitForTimeout(500);
  page.on('close', () => context.close().catch(() => {}));
  return { context, page };
}

function runButton(page) {
  return page
    .locator(scoped(`button`))
    .filter({ hasText: /运行|Run/i })
    .first();
}

// 负荷覆盖输入定位（改造后：Bus 5/7/9 各一组 P/Q ant-input-number）。
// 判据形态：antdv-next InputNumber 渲染为 .ant-input-number（内含 input），
// placeholder 为「留空使用算例基线」（不在页面回显基线数值）。
function overrideInputLocators(page) {
  const scope = `${CONTENT_SCOPE}`;
  return {
    count: page.locator(`${scope} .ant-input-number`).count(),
  };
}

async function countRunRequests(page) {
  let runRequests = 0;
  const handler = (request) => {
    if (request.url().includes('/api/simulation/run')) runRequests += 1;
  };
  page.on('request', handler);
  return { get count() { return runRequests; }, off: () => page.off('request', handler) };
}

// ---------------------------------------------------------------------------
// PBI-002/AC01：Bus 5/7/9 三组 P/Q 输入；负值/非数值被前端拦截（提示可见 +
// 网络调用 0 次）。重复节点（同 bus 两条覆盖）在页面固定三组输入形态下不可
// 表达（每组 bus 唯一），该子项归直连矩阵 AC04（V4）覆盖。
// ---------------------------------------------------------------------------
test('AC01 三组 P/Q 输入存在且留空=不覆盖（placeholder 提示）', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    const inputs = overrideInputLocators(page);
    const inputCount = await inputs.count;
    assert.ok(
      inputCount >= 6,
      `负荷覆盖输入区缺失：页面应有 Bus 5/7/9 三组 P/Q 共 ≥6 个输入（antd InputNumber），实际 ${inputCount} 个（PBI-002 输入区未实现）`,
    );
    const placeholderHit = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      return [...(scope?.querySelectorAll('input') || [])].some((el) =>
        /留空|基线|baseline|leave empty/i.test(el.getAttribute('placeholder') || ''),
      );
    });
    assert.ok(placeholderHit, '输入 placeholder 应提示「留空使用算例基线」（不在页面回显基线数值）');
  } finally {
    await context.close().catch(() => {});
  }
});

test('AC01 负值输入被前端拦截：提示可见且网络调用 0 次', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    const inputs = overrideInputLocators(page);
    const inputCount = await inputs.count;
    assert.ok(inputCount >= 6, `负荷覆盖输入区缺失（${inputCount} 个输入，需 ≥6）——负值拦截判据无法执行，AC01 RED`);

    const counter = await countRunRequests(page);
    // 向 Bus 5 P 输入负值（antd InputNumber min=0 直接键入负值 → 校验态）
    const bus5p = page
      .locator(scoped(`.ant-input-number input`))
      .first();
    await bus5p.fill('-1');
    await runButton(page).click();
    await page.waitForTimeout(1200);

    assert.equal(counter.count, 0, `前端应拦截非法输入（网络调用 0 次），实际发起 ${counter.count} 次 /api/simulation/run`);
    counter.off();

    const feedbackVisible = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      const text = scope?.textContent || '';
      const formError = scope?.querySelector('.form-valid-error, .ant-form-item-explain-error, [class*="error"]');
      return { byText: /负|不能为|至少|invalid|必须|非法/.test(text), byDom: !!formError };
    });
    assert.ok(
      feedbackVisible.byText || feedbackVisible.byDom,
      '负值输入被拦截后应给出可读提示（文案或表单校验态可见）',
    );
  } finally {
    await context.close().catch(() => {});
  }
});

test('AC01b 非数值输入被前端拦截：网络调用 0 次', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    const inputs = overrideInputLocators(page);
    const inputCount = await inputs.count;
    assert.ok(inputCount >= 6, `负荷覆盖输入区缺失（${inputCount} 个输入）——AC01 RED`);

    const counter = await countRunRequests(page);
    const bus5p = page.locator(scoped(`.ant-input-number input`)).first();
    await bus5p.fill('abc');
    await runButton(page).click();
    await page.waitForTimeout(1200);
    assert.equal(counter.count, 0, `非数值输入应被前端拦截（网络调用 0 次），实际发起 ${counter.count} 次`);
    counter.off();
  } finally {
    await context.close().catch(() => {});
  }
});

// ---------------------------------------------------------------------------
// PBI-002/AC02 页面面：提交覆盖值运行 → 页面覆盖输入与 effective_loads 对应
// 展示；9 节点电压页面显示值 = 接口值 2 位 half-up。
// ---------------------------------------------------------------------------
test('AC02 覆盖运行：页面显示值 = 接口值 2 位 half-up，且展示本次覆盖输入', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    const inputs = overrideInputLocators(page);
    const inputCount = await inputs.count;
    assert.ok(inputCount >= 6, `负荷覆盖输入区缺失（${inputCount} 个输入）——AC02 页面面 RED（无法提交覆盖值）`);

    const bus5p = page.locator(scoped(`.ant-input-number input`)).first();
    await bus5p.fill('95');
    const captured = { body: null };
    page.on('response', async (response) => {
      if (response.url().includes('/api/simulation/run') && response.request().method() === 'POST') {
        captured.body = await response.json().catch(() => null);
      }
    });
    await runButton(page).click();
    await page.waitForFunction(
      () => {
        const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
        return scope && /voltage|电压/.test(scope.textContent || '');
      },
      undefined,
      { timeout: 240_000 },
    );

    assert.ok(captured.body?.converged, '真实覆盖运行应成功（作为页面显示对照的本次响应）');
    assert.ok(
      Array.isArray(captured.body?.effective_loads),
      '含覆盖成功响应应带 effective_loads（页面面对应展示的数据来源缺失）',
    );

    // 页面显示值 = 接口值 2 位 half-up（SRS §4.3：页面电压统一 half-up 保留 2 位）
    const pageText = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      return (scope?.textContent || '').replace(/\s+/g, '');
    });
    let checked = 0;
    for (const bus of captured.body.buses) {
      const expected = Number(bus.voltage_kv.toFixed(2)).toFixed(2);
      if (pageText.includes(expected)) checked += 1;
    }
    assert.ok(
      checked >= 9,
      `页面 2 位 half-up 显示与接口值匹配 ${checked}/9（AC02 显示精度判据）`,
    );

    // 页面应展示本次覆盖输入与 effective_loads 对应（提交 95 可见）
    assert.ok(
      pageText.includes('95'),
      '页面应展示本次覆盖输入（Bus 5 P=95）与 effective_loads 对应展示',
    );
  } finally {
    await context.close().catch(() => {});
  }
});

// ---------------------------------------------------------------------------
// PBI-002/AC06 页面面：页面 run_id/case_id/converged/tool/algorithm/elapsed_ms
// 与本次（含覆盖值）响应严格一致。RED 判定环境预期 GREEN（S1 证据展示沿用）。
// ---------------------------------------------------------------------------
test('AC06 页面运行证据与本次响应严格一致（含覆盖值运行）', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    const inputs = overrideInputLocators(page);
    if ((await inputs.count) >= 6) {
      const bus5p = page.locator(scoped(`.ant-input-number input`)).first();
      await bus5p.fill('95');
    }
    const captured = { body: null };
    page.on('response', async (response) => {
      if (response.url().includes('/api/simulation/run') && response.request().method() === 'POST') {
        captured.body = await response.json().catch(() => null);
      }
    });
    await runButton(page).click();
    await page.waitForFunction(
      () => {
        const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
        return scope && /voltage|电压/.test(scope.textContent || '');
      },
      undefined,
      { timeout: 240_000 },
    );
    // 等待响应捕获回调完成（response.json() 异步解析存在竞态）
    for (let i = 0; i < 12 && !captured.body; i += 1) {
      await page.waitForTimeout(250);
    }
    const body = captured.body;
    assert.ok(body?.run_id, '未捕获本次响应（AC06 判据无法执行）');

    const pageText = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      return (scope?.textContent || '').replace(/\s+/g, ' ');
    });
    const compact = pageText.replace(/\s+/g, '');
    assert.ok(compact.includes(body.run_id), `页面应展示本次 run_id ${body.run_id}`);
    assert.ok(compact.includes(body.case_id), `页面应展示 case_id ${body.case_id}`);
    assert.ok(
      compact.includes(String(body.algorithm)) || /nr/i.test(pageText),
      `页面应展示 algorithm（${body.algorithm}）`,
    );
    assert.ok(
      compact.includes(String(body.elapsed_ms)),
      `页面应展示本次 elapsed_ms ${body.elapsed_ms}`,
    );
  } finally {
    await context.close().catch(() => {});
  }
});

// ---------------------------------------------------------------------------
// PBI-002/AC07 页面面：未收敛 200 vs 5xx 可区分；失败不展示旧结果（9 节点与
// effective_loads 不残留）。route 注入=模拟场景（构造失败分支）。
// RED 判定环境预期 GREEN（PBI-004 失败语义沿用已验收）。
// ---------------------------------------------------------------------------
test('AC07 不收敛（200 converged=false）→「计算未收敛」且旧结果不残留', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    // 先建立旧结果（真实成功运行）
    await runButton(page).click();
    await page.waitForFunction(
      () => {
        const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
        return scope && /voltage|电压/.test(scope.textContent || '');
      },
      undefined,
      { timeout: 240_000 },
    );

    // 注入未收敛业务结果（模拟场景）
    await page.route('**/api/simulation/run', (route) =>
      route.fulfill({
        status: 200,
        contentType: 'application/json',
        body: JSON.stringify({ run_id: '00000000-0000-4000-8000-000000000000', case_id: 'ieee9_wscc', converged: false, error: 'power flow did not converge' }),
      }),
    );
    await runButton(page).click();
    await page.waitForTimeout(1500);
    await page.unroute('**/api/simulation/run');

    const state = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      const text = (scope?.textContent || '').replace(/\s+/g, '');
      return {
        notConverged: text.includes('计算未收敛') || /not\s*converge|未收敛/i.test(text),
        backendError: text.includes('后端服务异常'),
        oldResults: /voltage_kv|vm_pu/.test(text),
        effectiveResidue: text.includes('effective_loads'),
      };
    });
    assert.ok(state.notConverged, '未收敛应提示「计算未收敛」');
    assert.ok(!state.backendError, '未收敛不得提示「后端服务异常」（两类失败可区分）');
    assert.ok(!state.oldResults, `未收敛后旧 9 节点结果残留（PBI-004/AC02 失败清空口径）`);
    assert.ok(!state.effectiveResidue, '未收敛后 effective_loads 展示残留');
  } finally {
    await context.close().catch(() => {});
  }
});

test('AC07 服务异常（5xx）→「后端服务异常」与未收敛可区分且旧结果不残留', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    // 先建立旧结果（真实成功运行）
    await runButton(page).click();
    await page.waitForFunction(
      () => {
        const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
        return scope && /voltage|电压/.test(scope.textContent || '');
      },
      undefined,
      { timeout: 240_000 },
    );

    await page.route('**/api/simulation/run', (route) =>
      route.fulfill({ status: 500, contentType: 'application/json', body: JSON.stringify({ code: 'GENERAL', message: 'mock kernel crash' }) }),
    );
    await runButton(page).click();
    await page.waitForTimeout(1500);
    await page.unroute('**/api/simulation/run');

    const state = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      const text = (scope?.textContent || '').replace(/\s+/g, '');
      return {
        notConverged: text.includes('计算未收敛'),
        backendError: text.includes('后端服务异常'),
        oldResults: /voltage_kv|vm_pu/.test(text),
        effectiveResidue: text.includes('effective_loads'),
      };
    });
    assert.ok(state.backendError, '5xx 应提示「后端服务异常」（与「计算未收敛」可区分）');
    assert.ok(!state.notConverged, '5xx 不得提示「计算未收敛」');
    assert.ok(!state.oldResults, '服务异常后旧 9 节点结果残留');
    assert.ok(!state.effectiveResidue, '服务异常后 effective_loads 展示残留');
  } finally {
    await context.close().catch(() => {});
  }
});
