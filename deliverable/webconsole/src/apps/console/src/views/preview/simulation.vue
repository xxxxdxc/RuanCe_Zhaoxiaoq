<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { useRoute } from 'vue-router';

import { useAccessStore, useUserStore } from '@vben/stores';

import type { SimulationBus } from '#/api/console/simulation';

import { runSimulation } from '#/api/console/simulation';
import { useAuthStore } from '#/store';

import { useSimulation } from './use-simulation';
import SimulationPermission from './simulation-permission.vue';

const route = useRoute();
const accessStore = useAccessStore();
const userStore = useUserStore();
const authStore = useAuthStore();
const isEngineer = computed(() =>
  Boolean(userStore.userInfo?.roles?.includes('SIMULATION_ENGINEER')),
);
const caseId = ref('ieee9_wscc');
const loggedIn = computed(() => Boolean(accessStore.accessToken));
const canGrant = computed(
  () =>
    loggedIn.value &&
    Boolean(userStore.userInfo?.roles?.includes('TENANT_ADMIN')),
);
const isPermissionPanel = computed(
  () => route.name === 'SimulationPermissions',
);
const permissionSessionKey = computed(
  () =>
    `${authStore.sessionVersion}:${userStore.userInfo?.userId ?? ''}:${loggedIn.value}`,
);
const accountName = computed(
  () => userStore.userInfo?.username || '已登录账号',
);
const { elapsedMs, error, reset, result, run, running } = useSimulation({
  getSessionKey: () =>
    loggedIn.value
      ? `${authStore.sessionVersion}:${userStore.userInfo?.userId ?? ''}`
      : '',
  runCase: runSimulation,
});
// Simulation and permission pages share this component; reset on navigation.
watch(() => route.name, reset, { flush: 'sync' });
const statusLabel = computed(() =>
  running.value
    ? '计算中'
    : error.value
      ? '运行失败'
      : result.value
        ? '计算完成'
        : '待运行',
);

function incrementDecimalDigits(digitsText: string): string {
  const digits = digitsText.split('');
  let carry = 1;
  for (let i = digits.length - 1; i >= 0 && carry > 0; i--) {
    const sum = Number(digits[i]) + carry;
    digits[i] = String(sum % 10);
    carry = Math.floor(sum / 10);
  }
  return (carry > 0 ? '1' : '') + digits.join('');
}

/** Decimal half-up formatting; avoids binary toFixed rounding drift (e.g. 336.535 -> 336.54). */
function formatHalfUp(value: number, places: number): string {
  if (!Number.isFinite(value)) return '—';
  const negative = value < 0;
  const raw = Math.abs(value).toString();
  if (raw.includes('e')) return value.toFixed(places);
  const [integerPart = '0', fractionPart = ''] = raw.split('.');
  let scaled = integerPart + fractionPart.slice(0, places).padEnd(places, '0');
  if (fractionPart.length > places && fractionPart[places] >= '5') {
    scaled = incrementDecimalDigits(scaled);
  }
  const padded = scaled.padStart(places + 1, '0');
  const head = padded.slice(0, padded.length - places);
  const tail = padded.slice(padded.length - places);
  return `${negative ? '-' : ''}${head}.${tail}`;
}

function formatVoltage(value: number): string {
  return formatHalfUp(value, 2);
}

function formatVmPu(value: number): string {
  return formatHalfUp(value, 6);
}

const elapsedText = computed(() => {
  if (elapsedMs.value === null) return '';
  return `${formatHalfUp(Math.max(0, elapsedMs.value) / 1000, 2)} s`;
});
const elapsedLabel = computed(() => `前端总耗时 ${elapsedText.value}`);

type BusSortMode = 'id-asc' | 'id-desc' | 'voltage-asc' | 'voltage-desc';

const DEFAULT_SORT_MODE: BusSortMode = 'id-asc';
const sortMode = ref<BusSortMode>(DEFAULT_SORT_MODE);
// A new batch of results (new run, case change, account switch) starts from id-asc.
watch(result, () => {
  sortMode.value = DEFAULT_SORT_MODE;
});

function compareBuses(a: SimulationBus, b: SimulationBus): number {
  switch (sortMode.value) {
    case 'id-desc': {
      return b.id - a.id;
    }
    case 'voltage-asc': {
      // Raw numeric values, not the rounded display strings; ties fall back to id asc.
      return a.voltage_kv - b.voltage_kv || a.id - b.id;
    }
    case 'voltage-desc': {
      return b.voltage_kv - a.voltage_kv || a.id - b.id;
    }
    default: {
      return a.id - b.id;
    }
  }
}

const sortedBuses = computed(() =>
  [...(result.value?.buses ?? [])].sort(compareBuses),
);
const hasNineNodeResult = computed(() => sortedBuses.value.length > 0);

function setSortMode(mode: BusSortMode) {
  sortMode.value = mode;
}

async function handleRun() {
  sortMode.value = DEFAULT_SORT_MODE;
  await run(caseId.value);
}
</script>

<template>
  <div class="preview-shell">
    <main id="simulation-preview" class="preview-main">
      <header class="workspace-header">
        <div class="breadcrumb">
          SConnect /
          {{ isPermissionPanel ? '仿真权限授权' : '电网仿真' }}
        </div>
        <div class="preview-identity" aria-label="当前登录状态">
          <span class="avatar" aria-hidden="true">用</span>
          <div>
            <strong>{{ loggedIn ? accountName : '未登录' }}</strong
            ><span>{{
              isEngineer ? '仿真工程师 · 可运行仿真' : '租户管理员 · 权限管理'
            }}</span>
          </div>
        </div>
      </header>
      <template v-if="isPermissionPanel">
        <SimulationPermission
          v-if="canGrant"
          :session-key="permissionSessionKey"
        />
        <section v-else class="preview-card" role="alert">
          仅已登录的租户管理员可使用仿真权限授权。请先登录租户管理员账号。
        </section>
      </template>
      <template v-else>
        <h1>电网仿真</h1>
        <p class="subtitle">选择示例电网，查看指定节点的电压结果。</p>
        <section class="preview-card" aria-labelledby="case-heading">
          <div class="section-heading">
            <h2 id="case-heading">仿真算例</h2>
            <span class="example-badge">真实计算</span>
          </div>
          <label class="field-label" for="simulation-case">示例电网</label>
          <select
            id="simulation-case"
            v-model="caseId"
            class="case-select"
            :disabled="running"
            @change="reset"
          >
            <option value="ieee9_wscc">IEEE 9 节点（WSCC）</option>
          </select>
          <dl class="case-details">
            <div>
              <dt>算例标识</dt>
              <dd>{{ caseId }}</dd>
            </div>
            <div>
              <dt>检查节点</dt>
              <dd>Bus 5</dd>
            </div>
            <div>
              <dt>系统频率</dt>
              <dd>60 Hz</dd>
            </div>
          </dl>
          <button
            class="run-button"
            type="button"
            :disabled="running"
            :aria-busy="running"
            @click="handleRun"
          >
            {{ running ? '计算中，请稍候…' : '运行仿真' }}
          </button>
          <p class="helper">
            点击后提交当前算例，频率由后端固定算例读取。首次计算可能需要等待内核预热。
          </p>
        </section>
        <section class="preview-card results" aria-labelledby="result-heading">
          <div class="section-heading">
            <h2 id="result-heading">运行结果</h2>
            <span
              class="status"
              :class="{ ready: result, failed: error }"
              role="status"
              aria-live="polite"
            >
              {{ statusLabel }}
            </span>
          </div>
          <p
            v-if="elapsedMs !== null"
            class="elapsed"
            data-testid="elapsed"
            :aria-label="elapsedLabel"
            :title="elapsedLabel"
          >
            前端总耗时：<strong>{{ elapsedText }}</strong>
          </p>
          <div v-if="result" class="result-grid" aria-live="polite">
            <div>
              <span class="result-label">指定节点</span
              ><strong>Bus {{ result.check_node.bus_id }}</strong>
            </div>
            <div>
              <span class="result-label">节点电压</span
              ><strong
                >{{ formatVoltage(result.check_node.voltage_kv) }}
                <small>{{ result.check_node.unit }}</small></strong
              >
            </div>
            <div>
              <span class="result-label">原始电压（未舍入）</span
              ><strong
                >{{ result.check_node.voltage_kv }}
                <small>{{ result.check_node.unit }}</small></strong
              >
            </div>
          </div>
          <p v-else class="empty-result">
            {{
              running
                ? '正在等待后端计算结果…'
                : error
                  ? '本次运行无有效结果，请查看下方错误提示。'
                  : '选择算例并点击“运行仿真”，此处将展示后端返回的节点、电压和单位。'
            }}
          </p>
          <p v-if="result" class="helper">
            算例：{{ result.case_id }}；上方“原始电压”为后端返回精度，供核对。
          </p>
          <div v-if="hasNineNodeResult" class="nine-node">
            <h3 id="nine-node-heading">九节点电压结果</h3>
            <div class="sort-toolbar" role="group" aria-label="九节点结果排序">
              <button
                type="button"
                class="sort-button"
                :class="{ selected: sortMode === 'id-asc' }"
                :aria-pressed="sortMode === 'id-asc'"
                data-testid="sort-id-asc"
                @click="setSortMode('id-asc')"
              >
                编号升序
              </button>
              <button
                type="button"
                class="sort-button"
                :class="{ selected: sortMode === 'id-desc' }"
                :aria-pressed="sortMode === 'id-desc'"
                data-testid="sort-id-desc"
                @click="setSortMode('id-desc')"
              >
                编号降序
              </button>
              <button
                type="button"
                class="sort-button"
                :class="{ selected: sortMode === 'voltage-asc' }"
                :aria-pressed="sortMode === 'voltage-asc'"
                data-testid="sort-voltage-asc"
                @click="setSortMode('voltage-asc')"
              >
                电压升序
              </button>
              <button
                type="button"
                class="sort-button"
                :class="{ selected: sortMode === 'voltage-desc' }"
                :aria-pressed="sortMode === 'voltage-desc'"
                data-testid="sort-voltage-desc"
                @click="setSortMode('voltage-desc')"
              >
                电压降序
              </button>
            </div>
            <div class="nine-node-scroll">
              <table
                class="nine-node-table"
                data-testid="nine-node-table"
                aria-labelledby="nine-node-heading"
              >
                <thead>
                  <tr>
                    <th scope="col">节点编号</th>
                    <th scope="col">实际电压</th>
                    <th scope="col">单位</th>
                    <th scope="col">标幺值 vm_pu</th>
                  </tr>
                </thead>
                <tbody>
                  <tr
                    v-for="bus in sortedBuses"
                    :key="bus.id"
                    data-testid="bus-row"
                    :data-bus-id="bus.id"
                  >
                    <td>Bus {{ bus.id }}</td>
                    <td data-testid="bus-voltage">
                      {{ formatVoltage(bus.voltage_kv) }}
                    </td>
                    <td data-testid="bus-unit">kV</td>
                    <td data-testid="bus-vm-pu">{{ formatVmPu(bus.vm_pu) }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>
        </section>
        <section
          class="error-placeholder"
          :class="{ 'has-error': error }"
          aria-labelledby="error-heading"
        >
          <h2 id="error-heading">运行提示</h2>
          <p v-if="error" role="alert">{{ error }}</p>
          <p v-else>
            尚无错误。每次运行前会清除旧结果；失败时不展示历史电压或示例值。
          </p>
        </section>
      </template>
    </main>
  </div>
</template>

<style scoped>
.preview-shell {
  min-height: 100%;
  display: flex;
  background: #f5f7fa;
  color: #1f2937;
}
.preview-sidebar {
  width: 240px;
  flex-shrink: 0;
  padding: 28px 20px;
  background: #fff;
  border-right: 1px solid #e5e7eb;
}
.brand {
  font-size: 25px;
}
.preview-sidebar p {
  margin: 12px 0 28px;
  color: #64748b;
  font-size: 13px;
}
.preview-link {
  display: block;
  margin-bottom: 8px;
  padding: 12px 16px;
  border-radius: 8px;
  color: #475569;
  text-decoration: none;
}
.preview-link:hover {
  background: #f5f3ff;
}
.preview-link.selected {
  background: #ede9fe;
  color: #6d28d9;
}
.sidebar-note {
  margin-top: 32px;
  color: #64748b;
  font-size: 12px;
  line-height: 1.8;
}
.workspace-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  flex-wrap: wrap;
  margin: -32px -32px 24px;
  padding: 18px 32px;
  background: #fff;
  border-bottom: 1px solid #e5e7eb;
}
.breadcrumb {
  color: #64748b;
  font-size: 14px;
}
.preview-identity {
  display: flex;
  align-items: center;
  gap: 10px;
}
.preview-identity strong {
  display: block;
  font-size: 14px;
  font-weight: 600;
}
.preview-identity span:not(.avatar) {
  display: block;
  margin-top: 4px;
  color: #64748b;
  font-size: 12px;
}
.avatar {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  background: #ede9fe;
  color: #6d28d9;
}
.entrance-button {
  display: inline-block;
  margin-top: 24px;
  text-decoration: none;
}
.preview-main {
  flex: 1;
  min-width: 0;
  padding: 32px;
}
.preview-main > section {
  max-width: 980px;
}
.preview-notice {
  padding: 14px 18px;
  border: 1px solid #fcd34d;
  border-radius: 8px;
  background: #fffbeb;
  color: #92400e;
  line-height: 1.7;
}
h1 {
  margin-top: 32px;
  font-size: 28px;
  font-weight: 600;
}
.subtitle {
  margin: 8px 0 24px;
  color: #64748b;
}
.preview-card {
  padding: 28px;
  border: 1px solid #e5e7eb;
  border-radius: 12px;
  background: #fff;
}
h2 {
  margin-bottom: 14px;
  font-size: 18px;
  font-weight: 600;
}
.preview-card p {
  margin-top: 10px;
  line-height: 1.7;
}
.section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 20px;
}
.section-heading h2 {
  margin: 0;
}
.example-badge {
  padding: 5px 10px;
  border-radius: 6px;
  background: #fffbeb;
  color: #92400e;
  font-size: 13px;
}
.field-label {
  display: block;
  margin-bottom: 8px;
  font-weight: 500;
}
.case-select {
  width: 100%;
  max-width: 480px;
  padding: 12px;
  border: 1px solid #cbd5e1;
  border-radius: 8px;
  background: #fff;
}
.case-details {
  display: flex;
  flex-wrap: wrap;
  gap: 24px 48px;
  margin: 24px 0;
}
.case-details dt,
.result-label {
  color: #64748b;
  font-size: 13px;
}
.case-details dd {
  margin: 6px 0 0;
  font-weight: 500;
}
.run-button {
  padding: 11px 24px;
  border: 0;
  border-radius: 8px;
  background: #6d28d9;
  color: #fff;
  cursor: pointer;
  font-weight: 500;
}
.run-button:hover {
  background: #5b21b6;
}
.run-button:disabled {
  opacity: 0.6;
  cursor: wait;
}
.run-button:focus-visible,
.case-select:focus-visible,
.preview-link:focus-visible {
  outline: 3px solid #a78bfa;
  outline-offset: 3px;
}
.helper {
  font-size: 13px;
  color: #64748b;
}
.results {
  margin-top: 24px;
}
.status {
  padding: 5px 12px;
  border-radius: 20px;
  background: #f1f5f9;
  color: #475569;
  font-size: 13px;
}
.status.ready {
  background: #ecfdf5;
  color: #047857;
}
.status.failed {
  background: #fef2f2;
  color: #b91c1c;
}
.elapsed {
  margin: 0 0 16px;
  color: #475569;
  font-size: 13px;
  font-variant-numeric: tabular-nums;
}
.elapsed strong {
  color: #1f2937;
  font-weight: 600;
}
.error-placeholder.has-error {
  border-color: #fca5a5;
  background: #fef2f2;
  color: #b91c1c;
}
.preview-notice a {
  text-decoration: underline;
  font-weight: 600;
}
.empty-result {
  padding: 28px 0;
  color: #64748b;
}
.result-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 24px;
  padding: 24px;
  border-radius: 8px;
  background: #f8fafc;
}
.result-label {
  display: block;
  margin-bottom: 10px;
}
.result-grid strong {
  font-size: 30px;
  font-weight: 600;
}
.result-grid small {
  font-size: 18px;
  font-weight: 400;
}
.nine-node {
  margin-top: 24px;
}
.nine-node h3 {
  margin: 0 0 12px;
  font-size: 16px;
  font-weight: 600;
}
.sort-toolbar {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 12px;
}
.sort-button {
  padding: 6px 14px;
  border: 1px solid #cbd5e1;
  border-radius: 6px;
  background: #fff;
  color: #475569;
  cursor: pointer;
  font-size: 13px;
}
.sort-button:hover {
  border-color: #a78bfa;
}
.sort-button.selected {
  border-color: #6d28d9;
  background: #ede9fe;
  color: #6d28d9;
  font-weight: 600;
}
.sort-button:focus-visible {
  outline: 3px solid #a78bfa;
  outline-offset: 2px;
}
.nine-node-scroll {
  overflow-x: auto;
}
.nine-node-table {
  width: 100%;
  border-collapse: collapse;
  font-variant-numeric: tabular-nums;
}
.nine-node-table th,
.nine-node-table td {
  padding: 10px 14px;
  border-bottom: 1px solid #e5e7eb;
  text-align: left;
  white-space: nowrap;
}
.nine-node-table th {
  background: #f8fafc;
  color: #475569;
  font-size: 13px;
  font-weight: 600;
}
.nine-node-table td {
  font-size: 14px;
}
.nine-node-table tbody tr:last-child td {
  border-bottom: 0;
}
.error-placeholder {
  margin-top: 24px;
  padding: 20px 24px;
  border: 1px dashed #cbd5e1;
  border-radius: 10px;
  color: #64748b;
}
.error-placeholder h2 {
  font-size: 15px;
  margin-bottom: 8px;
}
.error-placeholder p {
  font-size: 13px;
  line-height: 1.7;
}
@media (max-width: 640px) {
  .preview-shell {
    flex-direction: column;
  }
  .preview-sidebar {
    width: auto;
    border-right: 0;
    border-bottom: 1px solid #e5e7eb;
  }
  .preview-main {
    padding: 20px;
  }
  .workspace-header {
    margin: -20px -20px 20px;
    padding: 16px 20px;
  }
}
</style>
