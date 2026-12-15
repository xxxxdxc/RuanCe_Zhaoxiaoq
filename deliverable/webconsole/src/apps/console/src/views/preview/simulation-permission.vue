<script setup lang="ts">
import type { UserInfo } from '#/api/generated/schema';

import { computed, onMounted, onScopeDispose, ref, watch } from 'vue';

import {
  findSimulationGrantUsers,
  grantSimulationPermission,
} from '#/api/console/simulation-permission';

const props = defineProps<{ sessionKey: string }>();
const search = ref('');
const users = ref<UserInfo[]>([]);
const selectedId = ref('');
const page = ref(0);
const hasNext = ref(false);
const loading = ref(false);
const granting = ref(false);
const confirming = ref(false);
const error = ref('');
const success = ref('');
const selected = computed(() =>
  users.value.find((user) => user.id?.id === selectedId.value),
);
let controller: AbortController | undefined;
let sequence = 0;

function errorText(failure: unknown) {
  const value = failure as { response?: { status?: number }; message?: string };
  if (value?.response?.status === 403)
    return '当前账号没有相应角色或用户组管理权限，请联系租户管理员。';
  if (value?.response?.status === 401) return '登录已失效，请重新登录。';
  return value?.message || '操作失败，请检查后端连接后重试。';
}

function clearConfirmation() {
  confirming.value = false;
  error.value = '';
  success.value = '';
}

function reset() {
  ++sequence;
  controller?.abort();
  loading.value = false;
  granting.value = false;
  selectedId.value = '';
  users.value = [];
  page.value = 0;
  clearConfirmation();
}

async function loadUsers(nextPage = 0) {
  if (granting.value) return;
  controller?.abort();
  controller = new AbortController();
  const request = ++sequence;
  loading.value = true;
  selectedId.value = '';
  clearConfirmation();
  try {
    const data = await findSimulationGrantUsers(
      search.value.trim(),
      nextPage,
      controller.signal,
    );
    if (request !== sequence) return;
    users.value = (data.data ?? []).filter(
      (user) =>
        user.id?.id &&
        ['TENANT_ADMIN', 'CUSTOMER_USER'].includes(user.authority),
    );
    page.value = nextPage;
    hasNext.value = Boolean(data.hasNext);
  } catch (failure) {
    if (request === sequence) {
      users.value = [];
      error.value = errorText(failure);
    }
  } finally {
    if (request === sequence) loading.value = false;
  }
}

function searchUsers() {
  return loadUsers(0);
}
function previousPage() {
  return loadUsers(page.value - 1);
}
function nextPage() {
  return loadUsers(page.value + 1);
}
function prepareGrant() {
  if (selected.value) {
    clearConfirmation();
    confirming.value = true;
  }
}

async function confirmGrant() {
  if (!confirming.value || !selected.value?.id?.id || granting.value) return;
  const userId = selected.value.id.id;
  const request = ++sequence;
  controller = new AbortController();
  granting.value = true;
  error.value = '';
  success.value = '';
  try {
    const result = await grantSimulationPermission(userId, controller.signal);
    if (request !== sequence) return;
    success.value = `${result.email} ${result.alreadyGranted ? '已有' : '已配置'}仿真工程师授权。请用该账号重新登录并运行仿真，核验实际权限。`;
    confirming.value = false;
  } catch (failure) {
    if (request !== sequence) return;
    error.value = `${errorText(failure)} 操作可能已完成部分配置；可重试复用已有配置，不要视为授权成功。`;
  } finally {
    if (request === sequence) granting.value = false;
  }
}

watch(
  () => props.sessionKey,
  () => {
    reset();
    void loadUsers();
  },
);
onMounted(searchUsers);
onScopeDispose(reset);
</script>

<template>
  <section class="grant-panel" aria-labelledby="grant-title">
    <h1 id="grant-title">仿真权限授权</h1>
    <p>选择本租户的一个账号，只增加“运行仿真”权限，保留其原有权限。</p>
    <form class="search-row" @submit.prevent="searchUsers">
      <label for="grant-search">查找账号</label>
      <input
        id="grant-search"
        v-model="search"
        placeholder="输入邮箱或姓名"
        :disabled="granting || loading"
      />
      <button type="submit" :disabled="granting || loading">
        {{ loading ? '查询中…' : '查询' }}
      </button>
    </form>
    <label for="grant-user">授权账号</label>
    <select
      id="grant-user"
      v-model="selectedId"
      :disabled="granting || loading"
      @change="clearConfirmation"
    >
      <option value="">请选择账号</option>
      <option v-for="user in users" :key="user.id!.id" :value="user.id!.id">
        {{ user.email }}（{{
          user.authority === 'TENANT_ADMIN' ? '租户管理员' : '客户用户'
        }}）
      </option>
    </select>
    <div class="pagination">
      <button
        type="button"
        :disabled="page === 0 || loading || granting"
        @click="previousPage"
      >
        上一页
      </button>
      <span>第 {{ page + 1 }} 页</span>
      <button
        type="button"
        :disabled="!hasNext || loading || granting"
        @click="nextPage"
      >
        下一页
      </button>
    </div>
    <p v-if="!loading && !users.length && !error" role="status">
      没有找到可授权账号，请调整查询条件。
    </p>
    <p class="hint">
      仅租户管理员可操作。系统管理员及其他租户账号不在授权范围内。
    </p>
    <button
      v-if="!confirming"
      class="primary"
      type="button"
      :disabled="!selected || loading || granting"
      @click="prepareGrant"
    >
      授予仿真权限
    </button>
    <div v-else class="confirmation" role="group" aria-label="确认授权">
      <p>
        确认向 <strong>{{ selected?.email }}</strong> 授予仿真工程师权限？
      </p>
      <p>本次只增加 <code>SIMULATION:WRITE</code>，不会授予其他管理权限。</p>
      <button
        class="primary"
        type="button"
        :disabled="granting"
        @click="confirmGrant"
      >
        {{ granting ? '正在授权，请勿关闭页面…' : '确认授权' }}
      </button>
      <button type="button" :disabled="granting" @click="clearConfirmation">
        取消
      </button>
    </div>
    <p v-if="error" class="error" role="alert">{{ error }}</p>
    <p v-if="success" class="success" role="status">{{ success }}</p>
  </section>
</template>

<style scoped>
.grant-panel {
  max-width: 980px;
}
h1 {
  margin: 32px 0 16px;
  font-size: 28px;
  font-weight: 600;
}
p {
  margin: 12px 0;
  line-height: 1.7;
}
.search-row {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin: 24px 0;
}
label {
  display: block;
  font-weight: 500;
}
input,
select {
  padding: 12px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--card));
  color: hsl(var(--foreground));
}
input::placeholder {
  color: hsl(var(--muted-foreground));
}
input {
  width: min(100%, 360px);
}
select {
  display: block;
  width: 100%;
  max-width: 620px;
  margin-top: 8px;
}
button {
  padding: 10px 18px;
  border: 1px solid hsl(var(--border));
  border-radius: 8px;
  background: hsl(var(--card));
  color: hsl(var(--foreground));
  cursor: pointer;
}
button:disabled {
  cursor: not-allowed;
  opacity: 0.5;
}
.primary {
  border-color: hsl(var(--primary));
  background: hsl(var(--primary));
  color: hsl(var(--primary-foreground));
}
.pagination {
  display: flex;
  align-items: center;
  gap: 12px;
  margin: 16px 0;
}
.hint {
  color: hsl(var(--muted-foreground));
  font-size: 13px;
}
.confirmation {
  padding: 20px;
  border: 1px solid hsl(var(--primary) / 40%);
  border-radius: 12px;
  background: hsl(var(--primary) / 8%);
}
.confirmation button {
  margin-right: 12px;
}
.error,
.success {
  padding: 16px;
  border-radius: 8px;
}
.error {
  background: hsl(var(--destructive) / 12%);
  color: hsl(var(--foreground));
}
.success {
  background: hsl(var(--success) / 12%);
  color: hsl(var(--foreground));
}
button:focus-visible,
input:focus-visible,
select:focus-visible {
  outline: 3px solid hsl(var(--ring));
  outline-offset: 3px;
}
</style>
