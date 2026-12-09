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
  const context = vm.createContext({ AbortController, console, navigator: { language: 'zh-CN' } });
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

function grantBackend(overrides = {}) {
  const operator = { id: { id: 'admin' }, tenantId: { id: 'tenant' }, authority: 'TENANT_ADMIN' };
  const target = { id: { id: 'user' }, tenantId: { id: 'tenant' }, customerId: { id: 'customer' }, authority: 'CUSTOMER_USER', email: 'selected@example.com' };
  const state = { operator, target, roles: [], groups: [], members: [], bindings: [], calls: [], ...overrides };
  state.apiCall = async (method, url, options = {}) => {
    state.calls.push({ method, url, options });
    if (url === '/api/auth/user') return state.operator;
    if (url === '/api/user/{userId}') return state.target;
    if (url === '/api/roles') return { data: state.roles, hasNext: false };
    if (url === '/api/role') {
      const role = { ...options.body, id: { id: 'role', entityType: 'ROLE' }, tenantId: { id: 'tenant' } };
      state.roles.push(role); return role;
    }
    if (url === '/api/entityGroups/{ownerType}/{ownerId}/{groupType}') return { data: state.groups, hasNext: false };
    if (url === '/api/entityGroup') {
      const group = { ...options.body, id: { id: 'group', entityType: 'ENTITY_GROUP' } };
      state.groups.push(group); return group;
    }
    if (url === '/api/entityGroup/{entityGroupId}/users') return { data: state.members, hasNext: false };
    if (url === '/api/userGroup/{userGroupId}/groupPermissions') return [...state.bindings];
    if (url === '/api/groupPermission') {
      state.bindings.push(options.body); return options.body;
    }
    if (url === '/api/entityGroup/{entityGroupId}/addEntities') {
      assert.equal(JSON.stringify(options.body), '["user"]');
      state.members.push(state.target); return;
    }
    if (url === '/api/entityGroups/{entityType}/{entityId}') return state.members.length ? [{ id: 'group' }] : [];
    throw new Error(`Unexpected endpoint ${method} ${url}`);
  };
  return state;
}

async function loadGrant(backend) {
  return load('api/console/simulation-permission.ts', {
    '#/api/generated/client': { apiCall: backend.apiCall },
  });
}

test('grant creates only SIMULATION:WRITE and a target-owned, dedicated user group', async () => {
  const backend = grantBackend();
  const api = await loadGrant(backend);
  const result = await api.grantSimulationPermission('user');
  assert.equal(result.email, 'selected@example.com');
  const writes = backend.calls.filter(call => call.method === 'post');
  assert.deepEqual(writes.map(call => call.url), ['/api/role', '/api/entityGroup', '/api/groupPermission', '/api/entityGroup/{entityGroupId}/addEntities']);
  assert.equal(JSON.stringify(writes[0].options.body.permissions), '{"SIMULATION":["WRITE"]}');
  assert.equal(writes[1].options.body.ownerId.id, 'customer');
  assert.equal(writes[1].options.body.ownerId.entityType, 'CUSTOMER');
  assert.equal(writes[1].options.body.name, '仿真授权-user');
  assert.equal(writes[2].options.body.entityGroupId, undefined);
  assert.equal(writes[2].options.body.roleId.id, 'role');
});

test('retrying an already completed grant does not duplicate roles, groups or assignments', async () => {
  const backend = grantBackend();
  const api = await loadGrant(backend);
  await api.grantSimulationPermission('user');
  backend.calls.length = 0;
  const result = await api.grantSimulationPermission('user');
  assert.equal(result.alreadyGranted, true);
  assert.equal(backend.calls.filter(call => call.method === 'post').length, 0);
});

test('grant rejects SYS_ADMIN, non-admin operators, other tenants and system-admin targets', async () => {
  for (const overrides of [
    { operator: { tenantId: { id: 'tenant' }, authority: 'SYS_ADMIN' } },
    { operator: { tenantId: { id: 'tenant' }, authority: 'CUSTOMER_USER' } },
    { target: { id: { id: 'user' }, tenantId: { id: 'another-tenant' }, authority: 'CUSTOMER_USER' } },
    { target: { id: { id: 'user' }, tenantId: { id: 'tenant' }, authority: 'SYS_ADMIN' } },
  ]) {
    const backend = grantBackend(overrides);
    const api = await loadGrant(backend);
    await assert.rejects(api.grantSimulationPermission('user'), /租户管理员|当前租户/);
    assert.equal(backend.calls.filter(call => call.method === 'post').length, 0);
  }
});

test('a conflicting role is never overwritten to grant broader or different permissions', async () => {
  const backend = grantBackend({ roles: [{ name: '仿真工程师', type: 'GENERIC', tenantId: { id: 'tenant' }, permissions: { ALL: ['ALL'] } }] });
  const api = await loadGrant(backend);
  await assert.rejects(api.grantSimulationPermission('user'), /同名角色/);
  assert.equal(backend.calls.filter(call => call.method === 'post').length, 0);
});

test('a group containing another account is not granted simulation permissions', async () => {
  const backend = grantBackend({
    groups: [{ id: { id: 'group' }, name: '仿真授权-user', type: 'USER', ownerId: { id: 'customer', entityType: 'CUSTOMER' } }],
    members: [{ id: { id: 'other-user' } }],
  });
  const api = await loadGrant(backend);
  await assert.rejects(api.grantSimulationPermission('user'), /其他账号/);
  assert.equal(backend.calls.filter(call => call.url === '/api/groupPermission' || call.url.endsWith('/addEntities')).length, 0);
});

test('a group with other role bindings never receives the selected user', async () => {
  const backend = grantBackend({
    groups: [{ id: { id: 'group' }, name: '仿真授权-user', type: 'USER', ownerId: { id: 'customer', entityType: 'CUSTOMER' } }],
    bindings: [{ roleId: { id: 'broader-role' } }],
  });
  const api = await loadGrant(backend);
  await assert.rejects(api.grantSimulationPermission('user'), /其他权限配置/);
  assert.equal(backend.calls.filter(call => call.url.endsWith('/addEntities')).length, 0);
});

test('a tenant-owned target receives a tenant-owned group, never a null-customer group', async () => {
  const backend = grantBackend();
  backend.target.authority = 'TENANT_ADMIN';
  backend.target.customerId.id = '00000000-0000-0000-0000-000000000000';
  const api = await loadGrant(backend);
  await api.grantSimulationPermission('user');
  assert.equal(backend.groups[0].ownerId.entityType, 'TENANT');
  assert.equal(backend.groups[0].ownerId.id, 'tenant');
});


test('simulation permission matches server generic permissions and excludes SYS_ADMIN', async () => {
  const access = await load('utils/simulation-access.ts', {});
  const info = (genericPermissions) => ({ userPermissions: { genericPermissions } });
  for (const grants of [{ SIMULATION: ['WRITE'] }, { SIMULATION: ['ALL'] }, { ALL: ['WRITE'] }, { ALL: ['ALL'] }]) {
    assert.equal(access.hasSimulationPermission('CUSTOMER_USER', info(grants)), true);
    assert.equal(access.hasSimulationPermission('TENANT_ADMIN', info(grants)), true);
    assert.equal(access.hasSimulationPermission('SYS_ADMIN', info(grants)), false);
  }
  for (const grants of [{}, { ALL: ['READ'] }, { SIMULATION: ['READ'] }]) {
    assert.equal(access.hasSimulationPermission('CUSTOMER_USER', info(grants)), false);
  }
  assert.equal(access.hasSimulationPermission('CUSTOMER_USER', { userPermissions: { groupPermissions: { a: { operations: ['WRITE'] } } } }), false);
});

test('actual router guard protects formal and legacy paths and separates grant administration', async () => {
  const helper = await load('utils/simulation-access.ts', {});
  const access = { accessToken: 'token', isAccessChecked: true };
  const user = { userInfo: { roles: [] } };
  const callbacks = [];
  const router = { beforeEach: (fn) => callbacks.push(fn), afterEach() {} };
  const guard = await load('router/guard.ts', {
    '@vben/constants': { LOGIN_PATH: '/auth/login' },
    '@vben/preferences': { preferences: { transition: { progress: false }, app: { defaultHomePath: '/home' } } },
    '@vben/stores': { resetAllStores() {}, useAccessStore: () => access, useUserStore: () => user },
    '@vben/utils': { startProgress() {}, stopProgress() {} },
    '#/router/routes': { accessRoutes: [], coreRouteNames: ['Login', 'SimulationForbidden'] },
    '#/store': { useAuthStore: () => ({ sessionVersion: 0 }) },
    '#/store/setup': { useSetupStore: () => ({ load: async () => 'READY' }) },
    '#/utils/auth': { getLoginRedirect: (path) => path, takeLoginCallback: () => null },
    '#/utils/simulation-access': { canAccessSimulationPath: helper.canAccessSimulationPath },
    './access': { generateAccess() { throw new Error('unexpected generation'); } },
  });
  guard.createRouterGuard(router);
  const navigate = (path) => callbacks[1]({ path, fullPath: path, query: {}, meta: {} }, { query: {} });
  for (const path of ['/simulation/workspace', '/simulation/run', '/dev/entrance', '/dev/simulation']) {
    access.accessToken = null;
    assert.equal((await navigate(path)).path, '/auth/login');
    access.accessToken = 'token';
    user.userInfo.roles = ['CUSTOMER_USER'];
    assert.equal((await navigate(path)).name, 'SimulationForbidden');
    user.userInfo.roles = ['CUSTOMER_USER', 'SIMULATION_ENGINEER'];
    assert.equal(await navigate(path), true);
    user.userInfo.roles = ['SYS_ADMIN'];
    assert.equal((await navigate(path)).name, 'SimulationForbidden');
  }
  user.userInfo.roles = ['CUSTOMER_USER', 'SIMULATION_ENGINEER'];
  assert.equal((await navigate('/simulation/permissions')).name, 'SimulationForbidden');
  user.userInfo.roles = ['TENANT_ADMIN'];
  assert.equal(await navigate('/simulation/permissions'), true);
});


test('simulation menu has two permission-filtered pages and no workspace page', async () => {
  const current = { userInfo: { roles: ['TENANT_ADMIN'] } };
  const routes = await load('router/routes/modules/simulation.ts', {
    '@vben/stores': { useUserStore: () => current },
    '#/utils/simulation-access': { SIMULATION_ENGINEER: 'SIMULATION_ENGINEER' },
  });
  const parent = routes.default[0];
  assert.equal(routes.default.length, 1);
  assert.equal(parent.meta.title, '仿真工作台');
  assert.equal(parent.component, undefined);
  assert.equal(parent.children.length, 2);
  const visible = (roles) => parent.children.filter((route) => route.meta.authority.some((role) => roles.includes(role)));
  assert.deepEqual(Array.from(visible(['CUSTOMER_USER']), (route) => route.name), []);
  assert.deepEqual(Array.from(visible(['CUSTOMER_USER', 'SIMULATION_ENGINEER']), (route) => route.name), ['SimulationRun']);
  assert.deepEqual(Array.from(visible(['TENANT_ADMIN']), (route) => route.name), ['SimulationPermissions']);
  assert.deepEqual(Array.from(visible(['TENANT_ADMIN', 'SIMULATION_ENGINEER']), (route) => route.name), ['SimulationRun', 'SimulationPermissions']);
  assert.equal(parent.redirect(), '/simulation/permissions');
  current.userInfo.roles = ['CUSTOMER_USER', 'SIMULATION_ENGINEER'];
  assert.equal(parent.redirect(), '/simulation/run');
  assert.ok(parent.children[0].alias.includes('/simulation/workspace'));
  assert.ok(parent.children[0].alias.includes('/dev/entrance'));
});


async function loginHarness({ loginError, permissionError, permissions, userError, authority = 'CUSTOMER_USER' } = {}) {
  const helper = await load('utils/simulation-access.ts', {});
  const calls = [];
  const user = { userInfo: null, setUserInfo(value) { this.userInfo = value; } };
  const access = {
    accessToken: null, refreshToken: null, accessCodes: [], loginExpired: false,
    setAccessToken(value) { this.accessToken = value; },
    setRefreshToken(value) { this.refreshToken = value; },
    setAccessCodes(value) { this.accessCodes = value; },
    setLoginExpired(value) { this.loginExpired = value; },
  };
  let permissionFailure = permissionError;
  const api = await load('api/core/user.ts', {
    '#/utils/simulation-access': { hasSimulationPermission: helper.hasSimulationPermission, SIMULATION_ENGINEER: helper.SIMULATION_ENGINEER },
    '#/api/request': { requestClient: { async get(path, config) {
      calls.push({ path, config });
      if (path === '/auth/user') {
        if (userError) throw userError;
        return { id: { id: 'user' }, email: 'user@example.test', authority };
      }
      if (permissionFailure) throw permissionFailure;
      return permissions ?? { userPermissions: { genericPermissions: { SIMULATION: ['WRITE'] } } };
    } } },
  });
  let store;
  const module = await load('store/auth.ts', {
    'vue': { ref: vue.ref },
    'vue-router': { useRouter: () => ({ currentRoute: { value: { query: {}, fullPath: '/home' } }, replace: async () => {} }) },
    '@vben/constants': { LOGIN_PATH: '/auth/login' },
    '@vben/locales': { loadLocaleMessages: async () => {} },
    '@vben/preferences': { updatePreferences() {} },
    '@vben/stores': {
      useAccessStore: () => access, useUserStore: () => user,
      resetAllStores() { access.accessToken = null; access.refreshToken = null; access.accessCodes = []; user.userInfo = null; store?.$reset(); },
    },
    'antdv-next': { message: { error() {} }, notification: { success() {} } },
    'pinia': { defineStore: (_id, setup) => () => (store ??= vue.reactive(setup())) },
    '#/api': { getUserInfoApi: api.getUserInfoApi },
    '#/api/console/auth': { loginApi: async () => { if (loginError) throw loginError; return {}; }, logoutApi: async () => {} },
    '#/api/console/user': { getUserToken: async () => ({}) },
    '#/locales': { $t: (key) => key },
    '#/router': { resetRoutes() {} },
    '#/utils/auth': { getLoginRedirect: (_redirect, home) => home, getTokenClaims: () => ({ scopes: [authority], exp: Date.now() / 1000 + 3600 }) },
    './system': { useSystemStore: () => ({ loadSystemParams: async () => {} }) },
  });
  store = module.useAuthStore();
  return { store, access, user, calls, helper, setPermissionFailure(value) { permissionFailure = value; } };
}

for (const [label, permissionError] of [
  ['timeout', { code: 'ECONNABORTED', message: 'timeout exceeded' }],
  ['network', { message: 'Network Error' }],
  ['server', { response: { status: 500 } }],
  ['forbidden', { response: { status: 403 } }],
]) {
  test(`ordinary login survives permission ${label} failure without simulation access`, async () => {
    const h = await loginHarness({ permissionError });
    const info = await h.store.loginWithToken({ token: 'valid', refreshToken: 'refresh' });
    assert.equal(h.access.accessToken, 'valid');
    assert.equal(h.user.userInfo.username, 'user@example.test');
    assert.deepEqual(Array.from(info.roles), ['CUSTOMER_USER']);
    assert.deepEqual(Array.from(h.access.accessCodes), ['CUSTOMER_USER']);
    assert.equal(h.helper.canAccessSimulationPath('/simulation/run', info.roles), false);
    const config = h.calls.find((call) => call.path.includes('allowedPermissions')).config;
    assert.equal(config.timeout, 5000);
    assert.equal(config.skipErrorHandler, true);
  });
}

test('normal login keeps simulation capability, while switching to a failed lookup clears old capability', async () => {
  const h = await loginHarness();
  const pair = { token: 'first', refreshToken: 'refresh' };
  const first = await h.store.loginWithToken(pair);
  assert.equal(first.roles.includes('SIMULATION_ENGINEER'), true);
  h.setPermissionFailure({ response: { status: 503 } });
  const second = await h.store.loginWithToken({ ...pair, token: 'second' });
  assert.deepEqual(Array.from(second.roles), ['CUSTOMER_USER']);
  assert.equal(h.access.accessToken, 'second');
  assert.equal(h.user.userInfo.roles.includes('SIMULATION_ENGINEER'), false);
});

test('invalid credentials and permission authentication failures still reject login', async () => {
  for (const options of [
    { userError: { response: { status: 401 } } },
    { permissionError: { response: { status: 401 } } },
    { permissionError: { response: { status: 423 } } },
  ]) {
    const h = await loginHarness(options);
    await assert.rejects(h.store.loginWithToken({ token: 'invalid', refreshToken: 'refresh' }));
    assert.equal(h.access.accessToken, null);
    assert.equal(h.user.userInfo, null);
  }
});

test('system admin login does not depend on simulation permission lookup', async () => {
  const h = await loginHarness({ authority: 'SYS_ADMIN', permissionError: { message: 'Network Error' } });
  const info = await h.store.loginWithToken({ token: 'admin', refreshToken: 'refresh' });
  assert.deepEqual(Array.from(info.roles), ['SYS_ADMIN']);
  assert.equal(h.calls.length, 1);
});


test('wrong password still fails before fetching user or optional permissions', async () => {
  const h = await loginHarness({ loginError: { response: { status: 401 } } });
  await h.store.authLogin({ username: 'user@example.test', password: 'wrong' });
  assert.equal(h.access.accessToken, null);
  assert.equal(h.user.userInfo, null);
  assert.equal(h.calls.length, 0);
});

test('successful ordinary login has no simulation capability and tenant login preserves grant administration on lookup failure', async () => {
  const ordinary = await loginHarness({ permissions: { userPermissions: { genericPermissions: { ALL: ['READ'] } } } });
  const user = await ordinary.store.loginWithToken({ token: 'ordinary', refreshToken: 'refresh' });
  assert.deepEqual(Array.from(user.roles), ['CUSTOMER_USER']);
  const tenant = await loginHarness({ authority: 'TENANT_ADMIN', permissionError: { message: 'Network Error' } });
  const admin = await tenant.store.loginWithToken({ token: 'tenant', refreshToken: 'refresh' });
  assert.deepEqual(Array.from(admin.roles), ['TENANT_ADMIN']);
  assert.equal(tenant.helper.canAccessSimulationPath('/simulation/run', admin.roles), false);
  assert.equal(tenant.helper.canAccessSimulationPath('/simulation/permissions', admin.roles), true);
});
