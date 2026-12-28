// S1R-03 开发者自有单测（非 QA 冻结资产）：maskAccountName 页面脱敏（AUD-09 页面面）。
// Run from the repository root:
//   node --experimental-vm-modules --test script/test/simulation-mask-account.test.mjs
//
// 断言口径与 r3 冻结 E2E（TC-12 页面面）一致的方向：
//   - 任何邮箱形态输入，返回值不得包含输入原文（预览区渲染文本不得出现账号邮箱）；
//   - 演示账号走白名单展示名（smoke.sh 同源公开值）；
//   - 非邮箱字符串与空值的退化行为受控。
// 本文件未登记进 script/test/run.sh（该文件属 QA r3 冻结清单，本卡不得修改），
// 以显式命令运行，登记提议随 PR 记录移交。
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

const filename = path.join(src, 'views/preview/mask-account.ts');
const source = ts.transpileModule(fs.readFileSync(filename, 'utf8'), {
  compilerOptions: { target: ts.ScriptTarget.ES2022, module: ts.ModuleKind.ESNext },
  fileName: filename,
}).outputText;
const context = vm.createContext({ console });
const module = new vm.SourceTextModule(source, { context });
await module.link(() => {
  throw new Error('mask-account.ts 必须保持零依赖（纯函数）');
});
await module.evaluate();
const { maskAccountName } = module.namespace;

test('演示账号映射为白名单展示名，不含邮箱原文', () => {
  assert.equal(maskAccountName('tenant@sconnect.org'), '演示租户账号');
  assert.equal(maskAccountName('customer@sconnect.org'), '演示客户账号');
});

test('非演示邮箱渲染掩码形态，永不包含输入原文', () => {
  const masked = maskAccountName('some.user@example.com');
  assert.equal(masked, 'so***@example.com');
  assert.ok(!masked.includes('some.user@example.com'));

  const short = maskAccountName('a@b.co');
  assert.equal(short, 'a***@b.co');
  assert.ok(!short.includes('a@b.co'));
});

test('非邮箱字符串按前两位掩码，空值返回空串', () => {
  assert.equal(maskAccountName('ops'), 'op***');
  assert.equal(maskAccountName(''), '');
  for (const raw of ['ops', 'x@y']) {
    assert.ok(!maskAccountName(raw).includes(raw), `掩码值不得包含原文: ${raw}`);
  }
});
