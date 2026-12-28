// S2 冻结测试（QA，test/s2-freeze-r1）：PBI-005 r1 视觉一致性 AC01–08。
// 判据来源：sprints/S2/srs.md §7.0（PBI-005/AC01–08，S2 r1）；上游 CR-01~10
// 见 sprints/S2/ui-consistency-spec.md（AC 化后以 SRS AC 判据为准）。
// 只增不改：本文件是新增冻结资产，不修改任何 S1 冻结断言（r4 集合）。
//
// 运行（需候选前端 + 后端登录可达；vite dev server 形态，S1-016 判定口径）：
//   PLAYWRIGHT_CORE_PATH=<playwright-core 目录> S1_UI_BASE=http://localhost:3005 \
//     node --test script/test/ui/simulation-consistency-s2.e2e.mjs
//
// 环境变量：
//   S1_UI_BASE          前端地址（默认 http://localhost:3001）
//   S1_E2E_USER / S1_E2E_PASSWORD  登录账号（默认 tenant@sconnect.org/tenant，
//                       仓库公开演示账号，smoke.sh 同源，含 SIMULATION_ENGINEER 角色）
//   S1_CHROME_PATH      Chrome/Edge 可执行文件（默认探测常见安装路径）
//   PLAYWRIGHT_CORE_PATH / S1_UITEST_DIR  playwright-core 查找目录
//
// 环境未就绪时整体 t.skip（环境故障不是 RED，不得伪装成契约失败）。
//
// RED 判定环境（2026-12-29 冻结时点）：S1 已验收候选 07b92baa（integration/s1-final）——
// 无 PBI-005 改造。当前页面保留 D1–D10 差异（自绘 preview-shell/workspace-header、
// 紫色 #6d28d9、原生 select/button、硬编码浅色、无 i18n），预期 AC01–AC08 用例 RED；
// 其中 S1 已交付且本轮要求「保留」的 aria 标注（AC08 无障碍面）预期 GREEN。
// 主题令牌参考值（3451d113 design-tokens 冻结时点，供复核；断言用运行时令牌值）：
//   light: --background "0 0% 100%"  --card "0 0% 100%"  --foreground "210 6% 21%"
//          --border "240 5.9% 90%"   --primary "159.6875 100% 37.6471%"（#00C07F）
//          --ring "222.2 84% 4.9%"   --muted-foreground "240 3.8% 46.1%"
//          --success "144 57% 58%"   --warning "42 84% 61%"  --destructive "359.33 100% 65.1%"
//   dark:  --background "222.34deg 10.43% 12.27%"  --card 同 --foreground "0 0% 95%"
//          --border "215 27.9% 16.9%"  --ring "222.2 84% 4.9%"
// 品牌色阶（apps/console/src/adapter/design-tokens.ts）：#00C07F / hover #20CC91 /
// active #00B578；antdv-next 圆角 = radius × fontSize = 8px；--radius 0.5rem。
// 主题切换注入方式：vben dark 主题即 <html> 的 .dark 类作用域（dark.css），
// 测试用 classList 切换 .dark 触发 CSS 令牌反色（确定性）；antdv token 由
// preferences store 驱动，默认 dark 模式下断言品牌色（AC03）不受影响。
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
const DEVICE_LIST_PAGE = `${UI_BASE}/entities/devices`;

// 主题无关的语义令牌（明暗同值，见 design-tokens default.css/dark.css）
const BRAND = { base: [0, 192, 127], hover: [32, 204, 145], active: [0, 181, 120] }; // #00C07F/#20CC91/#00B578
const PURPLE = ['#6d28d9', '#5b21b6', '#a78bfa'];
const LIGHT_LITERAL = ['#f5f7fa', '#ffffff', '#e5e7eb'];
const STATE_LITERAL = ['#ecfdf5', '#047857', '#b91c1c', '#fffbeb', '#92400e'];
const VIEWPORTS = [
  [1920, 1080],
  [1366, 768],
  [768, 1024],
  [375, 812],
];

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

// ---- 颜色工具：判据一律用运行时令牌值比对计算样式 ------------------------

// "222.34deg 10.43% 12.27%" / "0 0% 100%" → [h, s, l]
function parseHslComponents(raw) {
  const m = String(raw).trim().match(/^([\d.]+)(?:deg)?\s+([\d.]+)%\s+([\d.]+)%$/);
  if (!m) return null;
  return [Number(m[1]), Number(m[2]), Number(m[3])];
}

function hslToRgb(h, s, l) {
  const hn = ((h % 360) + 360) % 360 / 360;
  const sn = s / 100;
  const ln = l / 100;
  if (sn === 0) {
    const v = Math.round(ln * 255);
    return [v, v, v];
  }
  const q = ln < 0.5 ? ln * (1 + sn) : ln + sn - ln * sn;
  const p = 2 * ln - q;
  const channel = (t) => {
    let tt = t;
    if (tt < 0) tt += 1;
    if (tt > 1) tt -= 1;
    if (tt < 1 / 6) return p + (q - p) * 6 * tt;
    if (tt < 1 / 2) return q;
    if (tt < 2 / 3) return p + (q - p) * (2 / 3 - tt) * 6;
    return p;
  };
  return [channel(hn + 1 / 3), channel(hn), channel(hn - 1 / 3)].map((v) => Math.round(v * 255));
}

// "rgb(r, g, b)" / "rgba(r, g, b, a)" → [r, g, b]
function parseComputedColor(value) {
  const m = String(value).match(/^rgba?\(([\d.]+),\s*([\d.]+),\s*([\d.]+)(?:,\s*([\d.]+))?\)$/);
  if (!m) return null;
  return [Number(m[1]), Number(m[2]), Number(m[3]), m[4] === undefined ? 1 : Number(m[4])];
}

function sameRgb(a, b, eps = 2) {
  if (!a || !b) return false;
  return [0, 1, 2].every((i) => Math.abs(a[i] - b[i]) <= eps);
}

function rgbHex(rgb) {
  return `#${rgb.slice(0, 3).map((v) => v.toString(16).padStart(2, '0')).join('')}`;
}

async function tokenRgb(page, name) {
  const raw = await page.evaluate(
    (token) => getComputedStyle(document.documentElement).getPropertyValue(token).trim(),
    name,
  );
  const comps = parseHslComponents(raw);
  assert.ok(comps, `主题令牌 ${name} 值无法解析: "${raw}"`);
  return hslToRgb(...comps);
}

// 页面可见元素的计算样式采集（在浏览器上下文内完成，只回传摘要）
async function collectStyles(page, maxNodes = 1500) {
  return page.evaluate((cap) => {
    const els = [...document.querySelectorAll('*')].slice(0, cap);
    const out = { backgrounds: [], colors: [], radii: [], fontSizes: [], outlines: [] };
    const push = (bucket, value) => {
      if (value && !bucket.includes(value)) bucket.push(value);
    };
    for (const el of els) {
      const cs = getComputedStyle(el);
      if (cs.display === 'none' || cs.visibility === 'hidden') continue;
      const rect = el.getBoundingClientRect();
      if (rect.width === 0 && rect.height === 0) continue;
      push(out.backgrounds, cs.backgroundColor);
      push(out.colors, cs.color);
      push(out.radii, cs.borderRadius);
      push(out.fontSizes, cs.fontSize);
      if (cs.outlineStyle !== 'none' && cs.outlineWidth !== '0px') {
        push(out.outlines, `${cs.outlineWidth} ${cs.outlineStyle} ${cs.outlineColor}`);
      }
    }
    return out;
  }, maxNodes);
}

function hexToRgb(hex) {
  return [
    parseInt(hex.slice(1, 3), 16),
    parseInt(hex.slice(3, 5), 16),
    parseInt(hex.slice(5, 7), 16),
  ];
}

function anyColorMatches(styles, prop, hexList, eps = 2) {
  const targets = hexList.map((hex) => hexToRgb(hex));
  return styles[prop].some((value) => {
    const rgb = parseComputedColor(value);
    return rgb && targets.some((t) => sameRgb(rgb, t, eps));
  });
}

async function setTheme(page, mode) {
  await page.evaluate((m) => {
    document.documentElement.classList.toggle('dark', m === 'dark');
  }, mode);
  await page.waitForTimeout(300);
}

// ---- 环境启动 --------------------------------------------------------------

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
  // 登录成功判据：应用外壳导航出现（「仿真工作台」菜单项）。
  await page.waitForFunction(
    () => (document.body.innerText || '').includes('仿真工作台'),
    undefined,
    { timeout: 60_000 },
  );
}

let envFailure = missingDependency;

before(async () => {
  if (missingDependency) return;
  try {
    browser = await playwright.chromium.launch({
      executablePath: chromePath(),
      headless: true,
    });
    const context = await browser.newContext({
      viewport: { width: 1920, height: 1080 },
      locale: 'zh-CN',
      timezoneId: 'Asia/Shanghai',
    });
    const page = await context.newPage();
    await login(page);
    await page.goto(SIM_PAGE, { waitUntil: 'domcontentloaded', timeout: 60_000 });
    await page.waitForTimeout(1500);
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
  if (!browser || envFailure) {
    t.skip(`[环境单列，非 RED] ${envFailure || '浏览器未启动'}`);
    return true;
  }
  return false;
}

async function freshPage(t) {
  if (skipIfUnavailable(t)) return null;
  const context = await browser.newContext({
    viewport: { width: 1920, height: 1080 },
    locale: 'zh-CN',
    timezoneId: 'Asia/Shanghai',
  });
  const page = await context.newPage();
  await login(page);
  page.on('close', () => context.close().catch(() => {}));
  return { context, page };
}

async function gotoSim(page) {
  await page.goto(SIM_PAGE, { waitUntil: 'domcontentloaded', timeout: 60_000 });
  // 页面主体出现（改造前 preview-shell / 改造后 Page 内容区均满足）
  await page.waitForFunction(
    () => document.querySelector('.preview-shell, [data-layout-region="page-content"]') !== null,
    undefined,
    { timeout: 30_000 },
  );
  await page.waitForTimeout(500);
}

// 内容区定位：改造后为框架内容区，改造前页面自绘壳即页面根。
// 断言以「页面内容」为边界（框架自身的全局元素不纳入自绘/字面色判定）。
// querySelector 用的合并选择器（querySelector('.a, .b') 返回首个命中，无歧义）。
const CONTENT_SCOPE = `.preview-shell, [data-layout-region="page-content"]`;
// locator 用的 scoped 选择器生成器：把限定符分别应用到两个候选根上，
// 避免 `.preview-shell, [data-layout-region] button` 的逗号歧义（前半段会
// 脱离 button 限定命中容器自身）。
function scoped(selector) {
  return `.preview-shell ${selector}, [data-layout-region="page-content"] ${selector}`;
}

// ---------------------------------------------------------------------------
// PBI-005/AC01（←CR-01, D4, D9）：平台框架内渲染；无自绘页头/身份卡/侧栏；
// 框架面包屑存在；与 device/list 布局量纲一致。
// ---------------------------------------------------------------------------
test('AC01 页面渲染于平台框架内且无自绘页头/壳/侧栏', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);

    // 自绘容器不得存在（D4/D9：workspace-header、preview-shell、preview-sidebar）
    for (const selector of ['.workspace-header', '.preview-shell', '.preview-sidebar']) {
      const count = await page.locator(selector).count();
      assert.equal(count, 0, `自绘容器 ${selector} 仍存在（D4/D9 未消除，${count} 处）`);
    }

    // 框架面包屑存在（CR-01：面包屑由框架 header 出）
    const breadcrumbCount = await page.evaluate(() => {
      const candidates = [
        ...document.querySelectorAll(
          '[class*="breadcrumb"], nav[aria-label*="breadcrumb" i], [data-layout-region="header"] ol li',
        ),
      ];
      return candidates.filter((el) => {
        const rect = el.getBoundingClientRect();
        return rect.width > 0 && rect.height > 0;
      }).length;
    });
    assert.ok(breadcrumbCount > 0, '框架面包屑不存在（页面应位于平台框架内）');

    // 框架量纲：侧栏 ∈ {224, 60}px、顶栏 50px（CR-01/§1.1 平台默认）
    const metrics = await page.evaluate(() => {
      const read = (el) => (el ? getComputedStyle(el).width : null);
      const sidebar = document.querySelector(
        '[data-layout-region="sidebar"], [class*="sidebar"]',
      );
      const header = document.querySelector(
        '[data-layout-region="header"], [class*="bg-header"]',
      );
      return {
        sidebar: read(sidebar),
        header: read(header),
        headerHeight: header ? getComputedStyle(header).height : null,
        hasSidebar: sidebar !== null,
        hasHeader: header !== null,
      };
    });
    assert.ok(metrics.hasHeader, '框架顶栏不存在');
    assert.equal(parseFloat(metrics.headerHeight), 50, `顶栏高度应为 50px，实际 ${metrics.headerHeight}`);
    if (metrics.hasSidebar) {
      const w = parseFloat(metrics.sidebar);
      assert.ok(
        [224, 60].includes(w),
        `侧栏宽度应为展开 224px / 折叠 60px，实际 ${metrics.sidebar}`,
      );
    } else {
      t.skip('框架侧栏未找到（当前视口下可能抽屉化）');
    }

    // 与 device/list 同会话布局量纲一致
    await page.goto(DEVICE_LIST_PAGE, { waitUntil: 'domcontentloaded', timeout: 60_000 });
    await page.waitForTimeout(1200);
    const deviceMetrics = await page.evaluate(() => {
      const read = (el) => (el ? getComputedStyle(el).width : null);
      const sidebar = document.querySelector('[data-layout-region="sidebar"], [class*="sidebar"]');
      const header = document.querySelector('[data-layout-region="header"], [class*="bg-header"]');
      return { sidebar: read(sidebar), headerHeight: header ? getComputedStyle(header).height : null };
    });
    assert.equal(
      parseFloat(metrics.headerHeight),
      parseFloat(deviceMetrics.headerHeight),
      '仿真页与 device/list 顶栏高度不一致',
    );
    if (metrics.hasSidebar && metrics.sidebar) {
      assert.equal(
        parseFloat(metrics.sidebar),
        parseFloat(deviceMetrics.sidebar),
        '仿真页与 device/list 侧栏宽度不一致',
      );
    }
  } finally {
    await context.close().catch(() => {});
  }
});

// ---------------------------------------------------------------------------
// PBI-005/AC02（←CR-02, D1）：背景/卡片/边框/文字取主题令牌；深浅各一轮；
// 深色下无硬编码浅色块。
// ---------------------------------------------------------------------------
for (const mode of ['dark', 'light']) {
  test(`AC02 ${mode} 主题下背景/卡片/边框/文字计算样式等于主题令牌`, async (t) => {
    const env = await freshPage(t);
    if (!env) return;
    const { context, page } = env;
    try {
      await gotoSim(page);
      await setTheme(page, mode);

      const tokens = {
        background: await tokenRgb(page, '--background'),
        card: await tokenRgb(page, '--card'),
        foreground: await tokenRgb(page, '--foreground'),
        border: await tokenRgb(page, '--border'),
      };

      // 页面主容器背景 == --background/--card 令牌（D1 落点：页面不再自设背景，
      // 判据对象是「页面关键元素」而非框架 body；S1 现状 .preview-shell 自设
      // #f5f7fa 破坏此判据）。
      const shellBg = parseComputedColor(await page.evaluate((sel) => {
        const el = document.querySelector(sel);
        return el ? getComputedStyle(el).backgroundColor : null;
      }, CONTENT_SCOPE));
      assert.ok(
        shellBg && (sameRgb(shellBg, tokens.background) || sameRgb(shellBg, tokens.card)),
        `页面主容器背景 ${shellBg && rgbHex(shellBg)} 不等于 --background/--card 令牌（${rgbHex(tokens.background)}；D1 硬编码底色未消除）`,
      );

      const styles = await collectStyles(page);

      // 内容区文字主色 == --foreground（D1：文字取令牌）
      assert.ok(
        styles.colors.some((v) => sameRgb(parseComputedColor(v), tokens.foreground)),
        `页面文字色集合中找不到 --foreground 令牌值 ${rgbHex(tokens.foreground)}`,
      );

      if (mode === 'dark') {
        // 深色下无硬编码浅色块（D1：#f5f7fa/#fff/#e5e7eb 不复现）
        assert.ok(
          !anyColorMatches(styles, 'backgrounds', LIGHT_LITERAL),
          `深色主题下页面仍存在硬编码浅色（#f5f7fa/#fff/#e5e7eb 命中）`,
        );
        // 深色下背景应有相当比例元素取 --background/--card 令牌（页面融入框架）
        const darkTokens = [tokens.background, await tokenRgb(page, '--card')];
        const tokenBacked = styles.backgrounds.filter((v) => {
          const rgb = parseComputedColor(v);
          return rgb && darkTokens.some((tk) => sameRgb(rgb, tk));
        }).length;
        assert.ok(
          tokenBacked > 0,
          '深色主题下没有任何元素背景取 --background/--card 令牌（页面自设配色孤岛）',
        );
      }
    } finally {
      await context.close().catch(() => {});
    }
  });
}

// ---------------------------------------------------------------------------
// PBI-005/AC03（←CR-03, D2）：品牌色三态 #00C07F/#20CC91/#00B578；无紫色系；
// 焦点环取 --ring。
// ---------------------------------------------------------------------------
test('AC03 主操作按钮品牌色三态正确且无紫色系', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);

    const styles = await collectStyles(page);
    assert.ok(
      !anyColorMatches(styles, 'backgrounds', PURPLE) &&
        !anyColorMatches(styles, 'colors', PURPLE) &&
        !anyColorMatches(styles, 'outlines', PURPLE),
      '页面仍存在紫色系（#6d28d9/#5b21b6/#a78bfa）计算样式（D2 品牌色偏离未消除）',
    );

    // 主操作按钮（运行仿真）三态
    const runButton = page
      .locator(scoped(`button`))
      .filter({ hasText: /运行|Run/i })
      .first();
    assert.ok((await runButton.count()) > 0, '未找到「运行」主操作按钮');
    await runButton.scrollIntoViewIfNeeded();

    const baseBg = parseComputedColor(await runButton.evaluate((el) => getComputedStyle(el).backgroundColor));
    assert.ok(
      sameRgb(baseBg, BRAND.base, 4),
      `主操作按钮背景 ${baseBg && rgbHex(baseBg)} 应为品牌色 #00C07F（${BRAND.base}）`,
    );

    await runButton.hover();
    await page.waitForTimeout(300);
    const hoverBg = parseComputedColor(await runButton.evaluate((el) => getComputedStyle(el).backgroundColor));
    assert.ok(
      sameRgb(hoverBg, BRAND.hover, 6),
      `主操作按钮 hover 背景 ${hoverBg && rgbHex(hoverBg)} 应为 #20CC91`,
    );

    // active 态（mousedown 保持）
    const box = await runButton.boundingBox();
    await page.mouse.move(box.x + box.width / 2, box.y + box.height / 2);
    await page.mouse.down();
    await page.waitForTimeout(200);
    const activeBg = parseComputedColor(await runButton.evaluate((el) => getComputedStyle(el).backgroundColor));
    await page.mouse.up();
    assert.ok(
      sameRgb(activeBg, BRAND.active, 6),
      `主操作按钮 active 背景 ${activeBg && rgbHex(activeBg)} 应为 #00B578`,
    );
  } finally {
    await context.close().catch(() => {});
  }
});

test('AC03b 焦点环取 --ring 令牌而非紫色/自定 outline', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);
    const ringRgb = await tokenRgb(page, '--ring');

    const focusables = page.locator(scoped(`button, select, input`));
    const total = await focusables.count();
    assert.ok(total > 0, '页面内容区无可聚焦控件');

    // 焦点环样式挂在 :focus-visible 上：programmatic focus() 不触发，
    // 用键盘 Tab 依次聚焦（真实用户路径）。
    await page.locator(scoped(`button`)).first().focus();
    let checked = 0;
    for (let i = 0; i < Math.min(total + 6, 16); i += 1) {
      await page.keyboard.press('Tab');
      await page.waitForTimeout(120);
      const outline = await page.evaluate((scopeSel) => {
        const scope = document.querySelector(scopeSel);
        if (!scope) return null;
        const el = [...scope.querySelectorAll('button, select, input')]
          .find((node) => node.matches(':focus-visible') || node === document.activeElement);
        if (!el) return null;
        const cs = getComputedStyle(el);
        return {
          style: cs.outlineStyle,
          width: cs.outlineWidth,
          color: cs.outlineColor,
          shadow: cs.boxShadow,
        };
      }, CONTENT_SCOPE);
      if (!outline) continue;
      const outlineRgb = parseComputedColor(outline.color);
      // 紫色焦点圈（D2/D5：outline 3px #a78bfa）必须消除
      assert.ok(
        !PURPLE.some((hex) => sameRgb(outlineRgb, hexToRgb(hex))) &&
          !PURPLE.some((hex) => (outline.shadow || '').toLowerCase().includes(hex)),
        `焦点环仍为紫色系（${outline.color} / ${outline.shadow}）`,
      );
      if (outline.style !== 'none' && outline.width !== '0px') {
        assert.ok(
          sameRgb(outlineRgb, ringRgb) ||
            (outline.shadow || '').includes('rgb'),
          `焦点环颜色 ${outline.color} 应取 --ring 令牌 ${rgbHex(ringRgb)}`,
        );
      }
      checked += 1;
    }
    assert.ok(checked > 0, '未能读取任何控件焦点态');
  } finally {
    await context.close().catch(() => {});
  }
});

// ---------------------------------------------------------------------------
// PBI-005/AC04（←CR-04/05, D5, D6）：字体栈/16px 基准/圆角 8px/标题区 px-6 py-4
// /标题 text-lg font-semibold；无 28px h1 自定字号。
// ---------------------------------------------------------------------------
test('AC04 字体/字号/圆角/标题区间距符合平台规范', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);

    // 基准字号 16px（--font-size-base）
    const rootFontSize = parseFloat(
      await page.evaluate(() => getComputedStyle(document.documentElement).fontSize),
    );
    assert.equal(rootFontSize, 16, `根字号应为 16px，实际 ${rootFontSize}px（D6 自定字号未消除）`);

    // 字体栈含全局令牌首段（-apple-system）
    const bodyFont = await page.evaluate(() => getComputedStyle(document.body).fontFamily);
    assert.ok(
      bodyFont.includes('-apple-system'),
      `字体栈与全局令牌不一致：${bodyFont}`,
    );

    const styles = await collectStyles(page);

    // 无 28px 标题字号（D6：h1 28px 不复现）
    const oversized = styles.fontSizes.filter((v) => parseFloat(v) === 28);
    assert.equal(oversized.length, 0, `仍存在 28px 自定标题字号（${oversized.length} 处）`);

    // 内容区主按钮圆角 = --radius（8px）（D5：卡片 12px/徽标 20px 不复现）
    const radiusToken = await page.evaluate(() =>
      getComputedStyle(document.documentElement).getPropertyValue('--radius').trim(),
    );
    const expectedRadius = radiusToken.includes('rem') ? parseFloat(radiusToken) * rootFontSize : parseFloat(radiusToken);
    const buttons = page.locator(scoped(`button`));
    const btnCount = Math.min(await buttons.count(), 10);
    assert.ok(btnCount > 0, '内容区无按钮可断言圆角');
    for (let i = 0; i < btnCount; i += 1) {
      const radius = parseFloat(await buttons.nth(i).evaluate((el) => getComputedStyle(el).borderRadius));
      assert.equal(
        radius,
        expectedRadius,
        `控件圆角应为 --radius（${expectedRadius}px），实际 ${radius}px（D5 圆角偏离未消除）`,
      );
    }

    // 页面标题区（Page 规范）：存在 padding 24px/16px 且标题 18px/600 的头部容器；
    // S1 现状自绘 workspace-header 不满足（其 padding/字号自定）。
    const pageHeader = await page.evaluate(() => {
      const els = [...document.querySelectorAll('div, section, header')];
      for (const el of els) {
        const cs = getComputedStyle(el);
        const pt = parseFloat(cs.paddingTop);
        const pb = parseFloat(cs.paddingBottom);
        const pl = parseFloat(cs.paddingLeft);
        const pr = parseFloat(cs.paddingRight);
        if (pt === 16 && pb === 16 && pl === 24 && pr === 24) {
          const title = [...el.querySelectorAll('div, h1, h2, h3, p')].find((node) => {
            const tcs = getComputedStyle(node);
            return parseFloat(tcs.fontSize) === 18 && Number(tcs.fontWeight) >= 600;
          });
          if (title) return { found: true, titleText: (title.textContent || '').trim().slice(0, 40) };
        }
      }
      return { found: false };
    });
    assert.ok(
      pageHeader.found,
      `未找到 Page 规范标题区（px-6 py-4 容器 + text-lg font-semibold 标题）；${
        pageHeader.titleText ? `候选容器标题: ${pageHeader.titleText}` : '页面未按 Page 组件规范组织标题'
      }`,
    );
  } finally {
    await context.close().catch(() => {});
  }
});

// ---------------------------------------------------------------------------
// PBI-005/AC05（←CR-06, D3）：平台控件（.ant-select/.ant-btn）；无原生
// <select>/<button> 裸标签。
// ---------------------------------------------------------------------------
test('AC05 交互控件使用平台组件且无原生 select/button 裸标签', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);

    const dom = await page.evaluate((scopeSel) => {
      const scope = document.querySelector(scopeSel);
      if (!scope) return null;
      const selects = scope.querySelectorAll('select');
      const buttons = [...scope.querySelectorAll('button')];
      const rawButtons = buttons.filter(
        (b) => !b.className.includes('ant-btn') && !b.className.includes('vben'),
      );
      const antSelects = scope.querySelectorAll('.ant-select');
      const antButtons = scope.querySelectorAll('.ant-btn');
      const inputNumbers = scope.querySelectorAll('.ant-input-number');
      return {
        rawSelects: selects.length,
        buttons: buttons.length,
        rawButtons: rawButtons.length,
        antSelects: antSelects.length,
        antButtons: antButtons.length,
        inputNumbers: inputNumbers.length,
      };
    }, CONTENT_SCOPE);
    assert.ok(dom, '页面内容区未找到（DOM 断言无法进行）');

    assert.equal(dom.rawSelects, 0, `存在原生 <select> 标签 ${dom.rawSelects} 处（D3 未消除：算例选择应为 antdv-next Select）`);
    assert.equal(dom.rawButtons, 0, `存在原生裸 <button> 标签 ${dom.rawButtons} 处（D3 未消除：应为 antdv-next Button）`);

    assert.ok(dom.antSelects > 0, '未找到平台 Select（.ant-select）——算例选择应使用 antdv-next Select');
    assert.ok(dom.antButtons > 0, '未找到平台 Button（.ant-btn）——运行/辅助操作应为 antdv-next Button');
  } finally {
    await context.close().catch(() => {});
  }
});

// ---------------------------------------------------------------------------
// PBI-005/AC06（←CR-08, D7）：五态齐备且颜色取语义令牌；加载 loading+disabled；
// 失败清空旧结果；无字面语义色。
// ---------------------------------------------------------------------------
test('AC06 待运行/空态提示可见且空态提示色取 --muted-foreground', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);
    // 初始态：结果区空态/待运行提示可见（提示元素色取 --muted-foreground，
    // CR-08/AC06；S1 现状页面提示为自定 slate 字面色 → RED）。
    const mutedComps = parseHslComponents(
      await page.evaluate(() => getComputedStyle(document.documentElement).getPropertyValue('--muted-foreground').trim()),
    );
    const mutedRgb = mutedComps ? hslToRgb(...mutedComps) : null;
    const idle = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      if (!scope) return null;
      const hits = [];
      for (const el of scope.querySelectorAll('p, span, div, dt, dd')) {
        const text = (el.textContent || '').trim();
        if (text.length <= 4 || el.children.length > 0) continue;
        const m = String(getComputedStyle(el).color).match(/rgba?\(([\d.]+),\s*([\d.]+),\s*([\d.]+)/);
        if (!m) continue;
        const rgb = [Number(m[1]), Number(m[2]), Number(m[3])];
        const spread = Math.max(...rgb) - Math.min(...rgb);
        if (spread < 40 && (rgb[0] + rgb[1] + rgb[2]) / 3 < 200) hits.push(rgb);
      }
      return { hits };
    });
    assert.ok(idle, '页面内容区未找到');
    assert.ok(idle.hits.length > 0, '待运行/空态阶段未见灰阶提示元素');
    const mutedMatch = idle.hits.some((rgb) =>
      mutedRgb && rgb.every((v, i) => Math.abs(v - mutedRgb[i]) <= 6),
    );
    assert.ok(
      mutedMatch,
      `空态提示色 ${JSON.stringify(idle.hits.slice(0, 3))} 未取 --muted-foreground 令牌（${JSON.stringify(mutedRgb)}；CR-08 语义令牌偏离）`,
    );
  } finally {
    await context.close().catch(() => {});
  }
});

test('AC06 加载态按钮 loading 且 disabled', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);
    // 拖住 run 请求，观察加载态（注入点不改变真实链路，仅延迟响应）
    await page.route('**/api/simulation/run', async (route) => {
      await new Promise((r) => setTimeout(r, 2500));
      await route.continue();
    });
    const runButton = page
      .locator(scoped(`button`))
      .filter({ hasText: /运行|Run/i })
      .first();
    await runButton.scrollIntoViewIfNeeded();
    await runButton.click();
    await page.waitForTimeout(600);
    const loadingState = await runButton.evaluate((el) => {
      const cs = getComputedStyle(el);
      return {
        classes: el.className,
        disabled: el.disabled,
        cursor: cs.cursor,
        opacity: cs.opacity,
      };
    });
    // 平台形态（CR-08/AC06）：antdv Button loading 态 = ant-btn-loading + disabled。
    // S1 现状原生 button 仅自置 disabled，无 loading 视觉 → RED。
    assert.ok(
      loadingState.classes.includes('ant-btn-loading'),
      `加载态按钮应取平台 Button loading 形态（ant-btn-loading）；实际 classes="${loadingState.classes}"（AC05 控件改造联动判据）`,
    );
    assert.equal(loadingState.disabled, true, '加载态按钮应 disabled');
    // 释放
    await page.waitForTimeout(2500);
    await page.unroute('**/api/simulation/run');
  } finally {
    await context.close().catch(() => {});
  }
});

test('AC06 成功态语义色取 --success 且无字面语义色', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);
    const runButton = page
      .locator(scoped(`button`))
      .filter({ hasText: /运行|Run/i })
      .first();
    await runButton.scrollIntoViewIfNeeded();
    await runButton.click();
    // 真实运行（真实内核，等待结果；首次可能预热）
    await page.waitForFunction(
      () => {
        const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
        return scope && /converged|收敛|成功|成功运行|voltage|电压/.test(scope.textContent || '');
      },
      undefined,
      { timeout: 240_000 },
    );

    const styles = await collectStyles(page);
    assert.ok(
      !anyColorMatches(styles, 'backgrounds', STATE_LITERAL) &&
        !anyColorMatches(styles, 'colors', STATE_LITERAL),
      '页面仍存在字面语义色（#ecfdf5/#047857/#b91c1c/#fffbeb/#92400e）（D7 语义色偏离未消除）',
    );

    const successRgb = hslToRgb(...parseHslComponents(
      await page.evaluate(() => getComputedStyle(document.documentElement).getPropertyValue('--success').trim()),
    ));
    const successFound = styles.backgrounds.some((v) => sameRgb(parseComputedColor(v), successRgb)) ||
      styles.colors.some((v) => sameRgb(parseComputedColor(v), successRgb));
    assert.ok(successFound, `成功态未使用 --success 语义令牌（${rgbHex(successRgb)} 未命中计算样式）`);
  } finally {
    await context.close().catch(() => {});
  }
});

test('AC06 失败态 alert 可见、取 --destructive 且旧结果清空', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);
    // 先取得一次真实成功结果（旧结果）
    const runButton = page
      .locator(scoped(`button`))
      .filter({ hasText: /运行|Run/i })
      .first();
    await runButton.scrollIntoViewIfNeeded();
    await runButton.click();
    await page.waitForFunction(
      () => {
        const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
        return scope && /voltage|电压/.test(scope.textContent || '');
      },
      undefined,
      { timeout: 240_000 },
    );

    // 注入 5xx 失败（模拟场景：仅构造失败分支，不作为计算正确性证据）
    await page.route('**/api/simulation/run', (route) =>
      route.fulfill({ status: 500, contentType: 'application/json', body: JSON.stringify({ code: 'GENERAL', message: 'mock failure' }) }),
    );
    await runButton.click();
    await page.waitForTimeout(1500);

    const failureState = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      const alert = scope?.querySelector('[role="alert"]');
      const alertColor = alert ? getComputedStyle(alert).color : null;
      const resultsGone =
        !scope || !/voltage_kv|vm_pu|电压/.test((scope.textContent || '').replace(/\s/g, ''));
      return { alertPresent: !!alert, alertText: alert ? (alert.textContent || '').trim().slice(0, 60) : '', alertColor, resultsGone };
    });
    await page.unroute('**/api/simulation/run');

    assert.ok(failureState.alertPresent, '失败态未出现 role="alert" 提示');
    assert.ok(failureState.resultsGone, `失败后旧 9 节点结果残留（PBI-004/AC02 失败清空口径）`);
    const destructiveRgb = hslToRgb(...parseHslComponents(
      await page.evaluate(() => getComputedStyle(document.documentElement).getPropertyValue('--destructive').trim()),
    ));
    assert.ok(
      sameRgb(parseComputedColor(failureState.alertColor), destructiveRgb, 6),
      `失败提示色 ${failureState.alertColor} 应取 --destructive 语义令牌 ${rgbHex(destructiveRgb)}（D7 字面色未消除）`,
    );
  } finally {
    await context.close().catch(() => {});
  }
});

// ---------------------------------------------------------------------------
// PBI-005/AC07（←CR-09, D10）：四档分辨率 × 明暗主题无横向滚动；移动断点行为
// 与控制台其它页面一致。
// ---------------------------------------------------------------------------
for (const [width, height] of VIEWPORTS) {
  for (const mode of ['dark', 'light']) {
    test(`AC07 ${width}x${height} ${mode} 无横向滚动且移动断点行为一致`, async (t) => {
      const env = await freshPage(t);
      if (!env) return;
      const { context, page } = env;
      try {
        await page.setViewportSize({ width, height });
        await gotoSim(page);
        await setTheme(page, mode);
        await page.waitForTimeout(400);

        const overflow = await page.evaluate(() => {
          const doc = document.documentElement;
          const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
          return {
            docScroll: doc.scrollWidth,
            docClient: doc.clientWidth,
            scopeScroll: scope ? scope.scrollWidth : null,
            scopeClient: scope ? scope.clientWidth : null,
          };
        });
        assert.ok(
          overflow.docScroll <= overflow.docClient + 1,
          `${width} 视口出现横向滚动（scrollWidth ${overflow.docScroll} > clientWidth ${overflow.docClient}；D9 max-width:980px/自写断点未消除）`,
        );
        if (overflow.scopeScroll !== null) {
          assert.ok(
            overflow.scopeScroll <= overflow.scopeClient + 1,
            `内容区 ${width} 视口横向溢出（${overflow.scopeScroll} > ${overflow.scopeClient}）`,
          );
        }

        // 截图存证（RED/GREEN 阶段均可回看；路径写入运行输出）
        const shotDir = process.env.S2_SHOT_DIR || REPO_ROOT;
        const shotPath = `${shotDir}/s2-ac07-${width}-${mode}.png`.replace(/\\/g, '/');
        await page.screenshot({ path: shotPath, fullPage: false });
        console.log(`  [AC07 证据] ${shotPath}`);

        // 移动断点：375 下框架侧栏抽屉化（isMobile），与控制台其它页面一致
        if (width === 375) {
          const mobileBehavior = await page.evaluate(() => {
            const sidebar = document.querySelector('[data-layout-region="sidebar"], [class*="sidebar"]');
            if (!sidebar) return { sidebarPresent: false };
            const cs = getComputedStyle(sidebar);
            const rect = sidebar.getBoundingClientRect();
            return {
              sidebarPresent: true,
              position: cs.position,
              offscreen: rect.right <= 0 || rect.left >= window.innerWidth,
              hidden: cs.display === 'none' || cs.visibility === 'hidden',
              translate: cs.transform !== 'none',
            };
          });
          const deviceBehavior = await (async () => {
            await page.goto(DEVICE_LIST_PAGE, { waitUntil: 'domcontentloaded', timeout: 60_000 });
            await page.waitForTimeout(1000);
            return page.evaluate(() => {
              const sidebar = document.querySelector('[data-layout-region="sidebar"], [class*="sidebar"]');
              if (!sidebar) return { sidebarPresent: false };
              const cs = getComputedStyle(sidebar);
              const rect = sidebar.getBoundingClientRect();
              return {
                sidebarPresent: true,
                position: cs.position,
                offscreen: rect.right <= 0 || rect.left >= window.innerWidth,
                hidden: cs.display === 'none' || cs.visibility === 'hidden',
                translate: cs.transform !== 'none',
              };
            });
          })();
          if (mobileBehavior.sidebarPresent && deviceBehavior.sidebarPresent) {
            const simMobile =
              mobileBehavior.offscreen || mobileBehavior.hidden || mobileBehavior.translate;
            const devMobile = deviceBehavior.offscreen || deviceBehavior.hidden || deviceBehavior.translate;
            assert.equal(
              simMobile,
              devMobile,
              `375 视口移动断点行为与 device/list 不一致（sim=${JSON.stringify(mobileBehavior)} device=${JSON.stringify(deviceBehavior)}；D10 自写断点未消除）`,
            );
          }
        }
      } finally {
        await context.close().catch(() => {});
      }
    });
  }
}

// ---------------------------------------------------------------------------
// PBI-005/AC08（←CR-10, D8）：文案走 $t()（切 en_US 后关键文案变化，无硬编码
// 中文）；S1 既有 aria 标注（role=status/alert、aria-busy、aria-live）保留。
// ---------------------------------------------------------------------------
test('AC08 切换 en_US 后页面文案随语言变化且无硬编码中文', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);
    const zhText = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      return (scope?.textContent || '').replace(/\s+/g, ' ').trim();
    });
    assert.ok(zhText.length > 0, '页面内容为空');

    // 切到 en_US 的两条用户可达路径：
    // ① 顶栏语言切换 widget（vben LanguageToggle：逐顶栏按钮探测含 English 的菜单）；
    // ② 偏好注入（vben preferences 持久化在 localStorage 的 JSON，含 app.locale——
    //    改字段后 reload，等价于用户在偏好面板切换语言；07b92baa 现状未注册
    //    setSupportLanguages，语言下拉为空，①不可达时走 ②）。
    // 判据不变：en_US 状态下页面文案随语言变化且无硬编码中文（D8）。
    const allButtons = page.locator('button');
    const buttonTotal = await allButtons.count();
    let switched = false;
    for (let i = 0; i < buttonTotal && !switched; i += 1) {
      const btn = allButtons.nth(i);
      const box = await btn.boundingBox();
      if (!box || box.y < -10 || box.y > 60 || box.width === 0) continue;
      try {
        await btn.click({ timeout: 3000 });
        await page.waitForTimeout(400);
        const english = page.getByText('English', { exact: true }).first();
        if ((await english.count()) > 0) {
          await english.click();
          switched = true;
        } else {
          await page.keyboard.press('Escape');
        }
      } catch {
        // 不可点击的按钮跳过
      }
    }
    if (!switched) {
      // 偏好注入路径：vben preferences 持久化结构为
      //   `<ns>-preferences`: {value:{app:{...}}}（完整偏好）
      //   `<ns>-preferences-locale`: {value:"zh_CN"}（locale 独立键）
      // 两处一并改为 en_US 后 reload。
      const injected = await page.evaluate(() => {
        let touched = 0;
        for (const key of Object.keys(localStorage)) {
          if (!/preferences(-locale)?$/.test(key)) continue;
          const raw = localStorage.getItem(key);
          if (!raw) continue;
          try {
            const parsed = JSON.parse(raw);
            if (key.endsWith('-locale') && typeof parsed?.value === 'string') {
              parsed.value = 'en_US';
              localStorage.setItem(key, JSON.stringify(parsed));
              touched += 1;
            } else if (parsed && typeof parsed.value?.app?.locale === 'string') {
              parsed.value.app.locale = 'en_US';
              localStorage.setItem(key, JSON.stringify(parsed));
              touched += 1;
            }
          } catch {
            // 非 JSON 偏好项跳过
          }
        }
        return { touched };
      });
      if (!injected.touched) {
        t.skip('语言切换不可达：顶栏下拉无 English 项且 localStorage 中无偏好 locale 项');
        return;
      }
      await page.reload({ waitUntil: 'domcontentloaded', timeout: 60_000 });
      // 等「页面内容区重新渲染」后再取文案快照（否则空 scope 会造成假绿）
      await page.waitForFunction(
        () => document.querySelector('.preview-shell, [data-layout-region="page-content"]') !== null,
        undefined,
        { timeout: 30_000 },
      );
      await page.waitForTimeout(800);
    }

    const enState = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      const text = (scope?.textContent || '').trim();
      const cjk = text.match(/[\u4e00-\u9fff]/g);
      return { text, cjkCount: cjk ? cjk.length : 0 };
    });

    assert.ok(
      enState.text.length > 0,
      'en_US 状态下页面内容区为空（快照无效，判据不可执行）',
    );
    assert.ok(
      enState.cjkCount === 0,
      `en_US 下页面内容区仍有 ${enState.cjkCount} 个中文字符（D8 硬编码中文未消除）：「${enState.text.slice(0, 80)}…」`,
    );
    assert.notEqual(
      enState.text,
      zhText,
      '切换语言后页面文案未变化（文案未走 $t()）',
    );
  } finally {
    await context.close().catch(() => {});
  }
});

test('AC08b S1 既有 aria 标注保留（role=status/alert、aria-busy、aria-live）', async (t) => {
  const env = await freshPage(t);
  if (!env) return;
  const { context, page } = env;
  try {
    await gotoSim(page);
    // 初始态：status/aria-busy/aria-live（成功/加载分支的条件渲染）
    const aria = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      if (!scope) return null;
      return {
        status: scope.querySelectorAll('[role="status"]').length,
        ariaBusy: scope.querySelectorAll('[aria-busy]').length,
        ariaLive: scope.querySelectorAll('[aria-live]').length,
      };
    });
    assert.ok(aria, '页面内容区未找到');
    assert.ok(aria.status > 0, 'role="status" 标注缺失（S1 可访问性保留项丢失）');
    assert.ok(aria.ariaBusy > 0, 'aria-busy 标注缺失（S1 可访问性保留项丢失）');
    assert.ok(aria.ariaLive > 0, 'aria-live 标注缺失（S1 可访问性保留项丢失）');

    // role="alert" 挂在失败分支（条件渲染）：注入 5xx 后断言
    await page.route('**/api/simulation/run', (route) =>
      route.fulfill({ status: 500, contentType: 'application/json', body: JSON.stringify({ code: 'GENERAL', message: 'mock aria probe' }) }),
    );
    const runButton = page
      .locator(scoped(`button`))
      .filter({ hasText: /运行|Run/i })
      .first();
    await runButton.click();
    await page.waitForTimeout(1500);
    await page.unroute('**/api/simulation/run');
    const alertCount = await page.evaluate(() => {
      const scope = document.querySelector('.preview-shell, [data-layout-region="page-content"]');
      return scope ? scope.querySelectorAll('[role="alert"]').length : 0;
    });
    assert.ok(alertCount > 0, '失败态 role="alert" 标注缺失（S1 可访问性保留项丢失）');
  } finally {
    await context.close().catch(() => {});
  }
});
