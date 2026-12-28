// S1R-02 r3 新增（QA 冻结，TC-12 页面面）：真实运行后，页面不暴露账号邮箱等 PII。
// 只增不改：本文件是新增冻结资产，不修改既有 6 个冻结 E2E 用例。
//
//   PLAYWRIGHT_CORE_PATH=<playwright-core 目录> S1_UI_BASE=http://localhost:3001 \
//     node --test script/test/ui/simulation-pii-r3.e2e.mjs
//
// 断言范围（SRS PBI-004/AC04；AUD-09；S1R-03 修复口径「响应与页面同样不暴露」）：
//   1. 本次运行的网络响应体（/api/simulation/run）不得包含登录账号邮箱原文；
//   2. 仿真预览区（#simulation-preview）渲染文本不得包含登录账号邮箱原文。
// 不把应用外壳的账号菜单（页面右上角当前用户名，平台基线既有行为，非本轮 AC）
// 纳入断言：全页命中只记 diagnostic，作为展示层口径观察项移交 Architect——
// 若需升级为全页断言，属 SRS 口径变更，按 SDP 4.5 处理，不在 r3 私自扩大。
//
// 账号默认 tenant@sconnect.org/tenant（仓库公开演示账号，smoke.sh 同源，有仿真
// 权限）；S1_E2E_USER / S1_E2E_PASSWORD 可覆盖。环境未就绪时整体跳过（t.skip），
// 不让环境故障伪装成契约失败。
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { createRequire } from 'node:module';
import { after, before, test } from 'node:test';
import { fileURLToPath } from 'node:url';

const REPO_ROOT = fileURLToPath(new URL('../../../', import.meta.url));
const UI_BASE = (process.env.S1_UI_BASE || 'http://localhost:3001').replace(/\/$/, '');
const USER = process.env.S1_E2E_USER || 'tenant@sconnect.org';
const PASSWORD = process.env.S1_E2E_PASSWORD || 'tenant';
const EMAIL_MARK = USER; // 只对完整邮箱地址断言，不用裸 local-part（避免误命中界面普通词）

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
const missingDependency = playwright ? null : '缺少 playwright-core（设置 PLAYWRIGHT_CORE_PATH 或 npm i playwright-core）';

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
    // vite preview（S1R-01 固化链）构建的登录按钮无 type="submit"/可见「登录」文本，
    // 回车提交（探针实证有效，见 runs/S1R-02/logs/e2e-login-probe.png）。
    await page.locator('input[name="password"]').press('Enter');
  }
  // 登录成功判据：应用外壳导航出现（「仿真工作台」）。不用 pathname 判据——
  // preview 构建为哈希路由，登录后 pathname 停留 /auth/login（探针实证）。
  await page.waitForFunction(
    () => (document.body.innerText || '').includes('仿真工作台'),
    undefined,
    { timeout: 60_000 },
  );
}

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

after(async () => {
  await browser?.close().catch(() => {});
});

function skipIfUnavailable(t) {
  if (!envFailure) return false;
  t.skip(envFailure);
  return true;
}

async function openSimulation(t) {
  const context = await browser.newContext({
    viewport: { width: 1440, height: 900 },
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
    storageState,
  });
  const page = await context.newPage();
  const responses = [];
  page.on('response', (response) => {
    if (new URL(response.url()).pathname !== '/api/simulation/run') return;
    const entry = { status: response.status(), body: null, bodyReady: false };
    responses.push(entry);
    response.json()
      .then((body) => { entry.body = body; })
      .catch(() => { /* 非本次关注面 */ })
      .finally(() => { entry.bodyReady = true; });
  });
  t.after?.(async () => { await context.close().catch(() => {}); });

  // 路由形态兼容：preview 构建为哈希路由（#/simulation/run），dev server 为
  // history 路由（/simulation/run）。先试 hash，超时回退 pathname。
  const preview = page.locator('#simulation-preview');
  await page.goto(`${UI_BASE}/#/simulation/run`, { waitUntil: 'domcontentloaded', timeout: 60_000 });
  let visible = await preview.waitFor({ state: 'visible', timeout: 20_000 }).then(() => true).catch(() => false);
  if (!visible) {
    await page.goto(`${UI_BASE}/simulation/run`, { waitUntil: 'domcontentloaded', timeout: 60_000 });
    await preview.waitFor({ state: 'visible', timeout: 30_000 });
  }
  return { context, page, responses };
}

async function clickRun(page) {
  await page.getByRole('button', { name: /运行仿真|重新运行|再次运行/ }).first().click({ timeout: 15_000 });
}

async function waitForComplete(page, timeout = 150_000) {
  await page.waitForFunction(
    () => (document.querySelector('[role="status"]')?.textContent || '').includes('计算完成'),
    undefined,
    { timeout },
  );
}

test('真实运行后页面与运行响应不暴露账号邮箱原文（TC-12 页面面/AC04）', async (t) => {
  if (skipIfUnavailable(t)) return;
  const { page, responses } = await openSimulation(t);

  await clickRun(page);
  await waitForComplete(page);

  // 证据锚点：本次运行的 run_id 已渲染（确认真跑完了一次真实计算）。
  const runId = (await page.locator('[data-testid="run-id"]').innerText().catch(() => '')).trim();
  assert.match(runId, /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/,
    `页面应展示本次 run_id（UUID v4），实际「${runId}」`);

  // 面 1：运行网络响应体不含邮箱原文。
  const entry = [...responses].reverse().find((item) => item.bodyReady && item.body);
  assert.ok(entry, '应捕获到本次 /api/simulation/run 响应');
  const bodyStr = JSON.stringify(entry.body);
  const bodyIdx = bodyStr.indexOf(EMAIL_MARK);
  assert.ok(bodyIdx === -1,
    `运行响应体不得包含账号邮箱原文（命中上下文: …${bodyStr.slice(Math.max(0, bodyIdx - 80), bodyIdx + 80)}…）`);

  // 面 2：仿真预览区渲染文本不含邮箱原文（AUD-09 修复口径「页面同样不暴露」）。
  const previewText = (await page.locator('#simulation-preview').innerText().catch(() => ''))
    .replace(/\s+/g, ' ');
  assert.ok(previewText.length > 0, '仿真预览区应有渲染内容');
  const previewIdx = previewText.indexOf(EMAIL_MARK);
  assert.ok(previewIdx === -1,
    `仿真预览区不得包含账号邮箱原文（命中上下文: …${previewText.slice(Math.max(0, previewIdx - 100), previewIdx + 80)}…）`);

  // 展示层观察项（不作断言）：全页是否出现邮箱（如应用外壳账号菜单）。
  const wholePage = (await page.locator('body').innerText().catch(() => '')).replace(/\s+/g, ' ');
  if (wholePage.includes(EMAIL_MARK)) {
    t.diagnostic(`观察项（非断言）：全页出现账号邮箱原文（预计为应用外壳账号菜单，平台基线行为，移交 Architect 做展示层口径确认）`);
  }
});
