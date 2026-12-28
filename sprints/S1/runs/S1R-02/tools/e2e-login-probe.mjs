// 一次性诊断探针（非冻结资产）：3001 vite preview 下浏览器登录流程
import { createRequire } from 'node:module';
const req = createRequire(import.meta.url);
const playwright = req(req.resolve('playwright-core', {
  paths: ['D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/qa-s1016-candidate'],
}));
import fs from 'node:fs';

const UI_BASE = 'http://localhost:3001';
const USER = process.env.S1_E2E_USER || 'tenant@sconnect.org';
const PASSWORD = process.env.S1_E2E_PASSWORD || 'tenant';

const browser = await playwright.chromium.launch({
  executablePath: 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  headless: true,
});
const context = await browser.newContext({ viewport: { width: 1440, height: 900 }, locale: 'zh-CN' });
const page = await context.newPage();
page.on('console', (msg) => console.log('[console]', msg.type(), msg.text().slice(0, 160)));
page.on('requestfailed', (r) => console.log('[reqfail]', r.url().slice(0, 120), r.failure()?.errorText));
await page.goto(`${UI_BASE}/auth/login`, { waitUntil: 'domcontentloaded', timeout: 60000 });
console.log('page loaded:', page.url());
const user = page.locator('input[name="username"]');
await user.waitFor({ state: 'visible', timeout: 30000 });
await user.fill(USER);
await page.locator('input[name="password"]').fill(PASSWORD);
const submit = page.locator('button[type="submit"]:visible').filter({ hasText: '登录' }).first();
const count = await submit.count();
console.log('submit button count:', count);
if (count > 0) await submit.click({ timeout: 15000 });
else await page.locator('input[name="password"]').press('Enter');
await page.waitForTimeout(8000);
console.log('after submit url:', page.url());
console.log('pathname starts with /auth/login:', page.url().includes('/auth/login'));
await page.screenshot({ path: 'D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/qa/sprints/S1/runs/S1R-02/logs/e2e-login-probe.png', fullPage: false });
const bodyText = (await page.locator('body').innerText().catch(() => '')).replace(/\s+/g, ' ').slice(0, 300);
console.log('body text head:', bodyText);
await browser.close();
