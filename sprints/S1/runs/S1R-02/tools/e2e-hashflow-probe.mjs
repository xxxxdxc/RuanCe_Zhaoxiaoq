// 一次性诊断探针续（非冻结资产）：hash 路由下仿真页 + 真实运行全流程
import { createRequire } from 'node:module';
const req = createRequire(import.meta.url);
const playwright = req(req.resolve('playwright-core', {
  paths: ['D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/qa-s1016-candidate'],
}));

const UI_BASE = 'http://localhost:3001';
const USER = process.env.S1_E2E_USER || 'tenant@sconnect.org';
const PASSWORD = process.env.S1_E2E_PASSWORD || 'tenant';

const browser = await playwright.chromium.launch({
  executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  headless: true,
});
const context = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'zh-CN' });
const page = await context.newPage();
await page.goto(`${UI_BASE}/auth/login`, { waitUntil: 'domcontentloaded', timeout: 60000 });
await page.locator('input[name="username"]').fill(USER);
await page.locator('input[name="password"]').fill(PASSWORD);
await page.locator('input[name="password"]').press('Enter');
await page.waitForFunction(() => {
  const hash = location.hash || '';
  return !(location.pathname.startsWith('/auth/login') && !hash.startsWith('#/'));
}, undefined, { timeout: 60000 });
console.log('login ok, url:', page.url());

await page.goto(`${UI_BASE}/#/simulation/run`, { waitUntil: 'domcontentloaded' });
try {
  await page.locator('#simulation-preview').waitFor({ state: 'visible', timeout: 30000 });
  console.log('simulation preview visible, url:', page.url());
} catch {
  console.log('preview NOT visible at hash url; current url:', page.url());
  const t = (await page.locator('body').innerText().catch(() => '')).replace(/\s+/g, ' ').slice(0, 200);
  console.log('body head:', t);
  await browser.close();
  process.exit(2);
}
const btn = page.getByRole('button', { name: /运行仿真|重新运行|再次运行/ }).first();
console.log('run button count:', await btn.count());
await btn.click({ timeout: 15000 });
await page.waitForFunction(
  () => (document.querySelector('[role="status"]')?.textContent || '').includes('计算完成'),
  undefined, { timeout: 150000 },
);
const runId = (await page.locator('[data-testid="run-id"]').innerText().catch(() => '')).trim();
console.log('run-id rendered:', runId);
const previewText = (await page.locator('#simulation-preview').innerText().catch(() => '')).replace(/\s+/g, ' ');
console.log('preview contains email:', previewText.includes(USER));
const wholePage = (await page.locator('body').innerText().catch(() => '')).replace(/\s+/g, ' ');
console.log('whole page contains email:', wholePage.includes(USER));
await browser.close();
