<script setup lang="ts">
import { computed, ref, watch } from 'vue';
import { useRoute } from 'vue-router';

import { useAccessStore, useUserStore } from '@vben/stores';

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
const { error, reset, result, run, running } = useSimulation({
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

async function handleRun() {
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
          <div v-if="result" class="result-grid" aria-live="polite">
            <div>
              <span class="result-label">指定节点</span
              ><strong>Bus {{ result.check_node.bus_id }}</strong>
            </div>
            <div>
              <span class="result-label">节点电压</span
              ><strong
                >{{ result.check_node.voltage_kv.toFixed(2) }}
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
            算例：{{ result.case_id }}；后端原始电压：{{
              result.check_node.voltage_kv
            }}
            {{ result.check_node.unit }}（保留返回精度，供核对）。
          </p>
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
  background: hsl(var(--background-deep));
  color: hsl(var(--foreground));
}
.preview-sidebar {
  width: 240px;
  flex-shrink: 0;
  padding: 28px 20px;
  background: hsl(var(--card));
  border-right: 1px solid hsl(var(--border));
}
.brand {
  font-size: 25px;
}
.preview-sidebar p {
  margin: 12px 0 28px;
  color: hsl(var(--muted-foreground));
  font-size: 13px;
}
.preview-link {
  display: block;
  margin-bottom: 8px;
  padding: 12px 16px;
  border-radius: 8px;
  color: hsl(var(--muted-foreground));
  text-decoration: none;
}
.preview-link:hover {
  background: hsl(var(--primary) / 8%);
}
.preview-link.selected {
  background: hsl(var(--primary) / 12%);
  color: hsl(var(--primary));
}
.sidebar-note {
  margin-top: 32px;
  color: hsl(var(--muted-foreground));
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
  background: hsl(var(--card));
  border-bottom: 1px solid hsl(var(--border));
}
.breadcrumb {
  color: hsl(var(--muted-foreground));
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
  color: hsl(var(--muted-foreground));
  font-size: 12px;
}
.avatar {
  display: grid;
  place-items: center;
  width: 38px;
  height: 38px;
  border-radius: 50%;
  background: hsl(var(--primary) / 12%);
  color: hsl(var(--primary));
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
  border: 1px solid hsl(var(--warning) / 50%);
  border-radius: 8px;
  background: hsl(var(--card)) beb;
  color: hsl(var(--foreground));
  line-height: 1.7;
}
h1 {
  margin-top: 32px;
  font-size: 28px;
  font-weight: 600;
}
.subtitle {
  margin: 8px 0 24px;
  color: hsl(var(--muted-foreground));
}
.preview-card {
  padding: 28px;
  border: 1px solid hsl(var(--border));
  border-radius: 12px;
  background: hsl(var(--card));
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
  background: hsl(var(--card)) beb;
  color: hsl(var(--foreground));
  font-size: 13px;
}
.field-label {
  display: block;
  margin-bottom: 8px;
  font-weight: 500;
}
.case-select {
  color: hsl(var(--foreground));
  width: 100%;
  max-width: 480px;
  padding: 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--card));
}
.case-details {
  display: flex;
  flex-wrap: wrap;
  gap: 24px 48px;
  margin: 24px 0;
}
.case-details dt,
.result-label {
  color: hsl(var(--muted-foreground));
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
  background: hsl(var(--primary));
  color: hsl(var(--primary-foreground));
  cursor: pointer;
  font-weight: 500;
}
.run-button:hover {
  background: hsl(var(--primary) / 85%);
}
.run-button:disabled {
  opacity: 0.6;
  cursor: wait;
}
.run-button:focus-visible,
.case-select:focus-visible,
.preview-link:focus-visible {
  outline: 3px solid hsl(var(--ring));
  outline-offset: 3px;
}
.helper {
  font-size: 13px;
  color: hsl(var(--muted-foreground));
}
.results {
  margin-top: 24px;
}
.status {
  padding: 5px 12px;
  border-radius: 20px;
  background: hsl(var(--muted));
  color: hsl(var(--muted-foreground));
  font-size: 13px;
}
.status.ready {
  background: hsl(var(--success) / 12%);
  color: hsl(var(--foreground));
}
.status.failed {
  background: hsl(var(--destructive) / 12%);
  color: hsl(var(--foreground));
}
.error-placeholder.has-error {
  border-color: hsl(var(--destructive) / 50%);
  background: hsl(var(--destructive) / 12%);
  color: hsl(var(--foreground));
}
.preview-notice a {
  text-decoration: underline;
  font-weight: 600;
}
.empty-result {
  padding: 28px 0;
  color: hsl(var(--muted-foreground));
}
.result-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
  gap: 24px;
  padding: 24px;
  border-radius: 8px;
  background: hsl(var(--muted));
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
.error-placeholder {
  margin-top: 24px;
  padding: 20px 24px;
  border: 1px dashed hsl(var(--border));
  border-radius: 10px;
  color: hsl(var(--muted-foreground));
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
    border-bottom: 1px solid hsl(var(--border));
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
