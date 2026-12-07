<script setup lang="ts">
import { computed, ref } from 'vue';
import { RouterLink, useRoute } from 'vue-router';

const route = useRoute();
const isEntrance = computed(() => route.name === 'SimulationEntrancePreview');
const caseId = ref('ieee9_wscc');
const hasResult = ref(false);

function runPreview() {
  // 本地示例，不发送请求或执行潮流计算。
  hasResult.value = true;
}
</script>

<template>
  <div class="preview-shell">
    <aside class="preview-sidebar">
      <strong class="brand">SConnect</strong>
      <p>第一阶段 · 本地页面预览</p>
      <nav aria-label="预览导航">
        <RouterLink class="preview-link" :class="{ selected: isEntrance }" :aria-current="isEntrance ? 'page' : undefined" to="/dev/entrance">
          工作台
        </RouterLink>
        <RouterLink class="preview-link" :class="{ selected: !isEntrance }" :aria-current="!isEntrance ? 'page' : undefined" to="/dev/simulation">
          电网仿真
        </RouterLink>
      </nav>
      <div class="sidebar-note">入口路径<br />工作台 → 左侧菜单 → 电网仿真</div>
    </aside>
    <main id="simulation-preview" class="preview-main">
      <header class="workspace-header">
        <div class="breadcrumb">SConnect / {{ isEntrance ? '工作台' : '电网仿真' }}</div>
        <div class="preview-identity" aria-label="预览身份">
          <span class="avatar" aria-hidden="true">仿</span>
          <div><strong>仿真工程师（预览身份）</strong><span>未真实登录 · 角色权限待联调</span></div>
        </div>
      </header>
      <div class="preview-notice" role="status">
        开发预览：未登录，未连接后端。仿真工程师角色与普通账号权限待联调。
      </div>
      <template v-if="isEntrance">
        <h1>仿真工程师工作台</h1>
        <p class="subtitle">登录后入口设计 · 本地页面预览</p>
        <section class="preview-card" aria-labelledby="entrance-heading">
          <h2 id="entrance-heading">从这里进入电网仿真</h2>
          <p>点击左侧菜单“电网仿真”，进入算例选择与节点电压展示页面。</p>
          <p>本轮范围：一个固定算例、一个指定节点、一项电压结果。</p>
          <RouterLink class="run-button entrance-button" to="/dev/simulation">进入电网仿真 →</RouterLink>
        </section>
        <section class="error-placeholder" aria-labelledby="permission-heading">
          <h2 id="permission-heading">权限交接约定（待联调验证）</h2>
          <p>目标行为：仿真工程师可见并可进入仿真入口；普通账号不显示入口，直接访问时应拒绝进入。此行为须与组员 3 确认，并由服务端校验计算接口权限。</p>
          <p>当前展示的是预览身份，没有创建账号或执行权限检查，不能作为权限通过的证据。</p>
        </section>
      </template>
      <template v-else>
      <h1>电网仿真</h1>
      <p class="subtitle">选择示例电网，查看指定节点的电压结果。</p>
      <section class="preview-card" aria-labelledby="case-heading">
        <div class="section-heading">
          <h2 id="case-heading">仿真算例</h2>
          <span class="example-badge">示例数据 · 未调用后端</span>
        </div>
        <label class="field-label" for="simulation-case">示例电网</label>
        <select id="simulation-case" v-model="caseId" class="case-select">
          <option value="ieee9_wscc">IEEE 9 节点（WSCC）</option>
        </select>
        <dl class="case-details">
          <div><dt>算例标识</dt><dd>{{ caseId }}</dd></div>
          <div><dt>检查节点</dt><dd>Bus 5</dd></div>
          <div><dt>系统频率</dt><dd>60 Hz</dd></div>
        </dl>
        <button class="run-button" type="button" @click="runPreview">运行仿真</button>
        <p class="helper">当前按钮仅展示本地示例结果，不执行真实计算。</p>
      </section>
      <section class="preview-card results" aria-labelledby="result-heading">
        <div class="section-heading">
          <h2 id="result-heading">运行结果</h2>
          <span class="status" :class="{ ready: hasResult }" role="status" aria-live="polite">
            {{ hasResult ? '示例展示完成' : '待运行' }}
          </span>
        </div>
        <div v-if="hasResult" class="result-grid" aria-live="polite">
          <div><span class="result-label">指定节点</span><strong>Bus 5</strong></div>
          <div><span class="result-label">节点电压（示例数据）</span><strong>336.54 <small>kV</small></strong></div>
        </div>
        <p v-else class="empty-result">选择算例并点击“运行仿真”，此处将展示节点名称、电压值和单位。</p>
        <p class="helper">示例值来自组员 2 的算例交付，仅用于页面布局与字段交接。</p>
      </section>
      <section class="error-placeholder" aria-labelledby="error-heading">
        <h2 id="error-heading">错误提示区域</h2>
        <p>发生错误时在此显示原因，并清除旧结果。当前未连接后端，无实际错误返回。</p>
      </section>
      </template>
    </main>
  </div>
</template>

<style scoped>
.preview-shell { min-height: 100vh; display: flex; background: #f5f7fa; color: #1f2937; }
.preview-sidebar { width: 240px; flex-shrink: 0; padding: 28px 20px; background: #fff; border-right: 1px solid #e5e7eb; }
.brand { font-size: 25px; }
.preview-sidebar p { margin: 12px 0 28px; color: #64748b; font-size: 13px; }
.preview-link { display: block; margin-bottom: 8px; padding: 12px 16px; border-radius: 8px; color: #475569; text-decoration: none; }
.preview-link:hover { background: #f5f3ff; }
.preview-link.selected { background: #ede9fe; color: #6d28d9; }
.sidebar-note { margin-top: 32px; color: #64748b; font-size: 12px; line-height: 1.8; }
.workspace-header { display: flex; justify-content: space-between; align-items: center; gap: 20px; flex-wrap: wrap; margin: -32px -32px 24px; padding: 18px 32px; background: #fff; border-bottom: 1px solid #e5e7eb; }
.breadcrumb { color: #64748b; font-size: 14px; }
.preview-identity { display: flex; align-items: center; gap: 10px; }
.preview-identity strong { display: block; font-size: 14px; font-weight: 600; }
.preview-identity span:not(.avatar) { display: block; margin-top: 4px; color: #64748b; font-size: 12px; }
.avatar { display: grid; place-items: center; width: 38px; height: 38px; border-radius: 50%; background: #ede9fe; color: #6d28d9; }
.entrance-button { display: inline-block; margin-top: 24px; text-decoration: none; }
.preview-main { flex: 1; min-width: 0; padding: 32px; }
.preview-main > section { max-width: 980px; }
.preview-notice { padding: 14px 18px; border: 1px solid #fcd34d; border-radius: 8px; background: #fffbeb; color: #92400e; line-height: 1.7; }
h1 { margin-top: 32px; font-size: 28px; font-weight: 600; }
.subtitle { margin: 8px 0 24px; color: #64748b; }
.preview-card { padding: 28px; border: 1px solid #e5e7eb; border-radius: 12px; background: #fff; }
h2 { margin-bottom: 14px; font-size: 18px; font-weight: 600; }
.preview-card p { margin-top: 10px; line-height: 1.7; }
.section-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; margin-bottom: 20px; }
.section-heading h2 { margin: 0; }
.example-badge { padding: 5px 10px; border-radius: 6px; background: #fffbeb; color: #92400e; font-size: 13px; }
.field-label { display: block; margin-bottom: 8px; font-weight: 500; }
.case-select { width: 100%; max-width: 480px; padding: 12px; border: 1px solid #cbd5e1; border-radius: 8px; background: #fff; }
.case-details { display: flex; flex-wrap: wrap; gap: 24px 48px; margin: 24px 0; }
.case-details dt, .result-label { color: #64748b; font-size: 13px; }
.case-details dd { margin: 6px 0 0; font-weight: 500; }
.run-button { padding: 11px 24px; border: 0; border-radius: 8px; background: #6d28d9; color: #fff; cursor: pointer; font-weight: 500; }
.run-button:hover { background: #5b21b6; }
.run-button:focus-visible, .case-select:focus-visible, .preview-link:focus-visible { outline: 3px solid #a78bfa; outline-offset: 3px; }
.helper { font-size: 13px; color: #64748b; }
.results { margin-top: 24px; }
.status { padding: 5px 12px; border-radius: 20px; background: #f1f5f9; color: #475569; font-size: 13px; }
.status.ready { background: #ecfdf5; color: #047857; }
.empty-result { padding: 28px 0; color: #64748b; }
.result-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(180px, 1fr)); gap: 24px; padding: 24px; border-radius: 8px; background: #f8fafc; }
.result-label { display: block; margin-bottom: 10px; }
.result-grid strong { font-size: 30px; font-weight: 600; }
.result-grid small { font-size: 18px; font-weight: 400; }
.error-placeholder { margin-top: 24px; padding: 20px 24px; border: 1px dashed #cbd5e1; border-radius: 10px; color: #64748b; }
.error-placeholder h2 { font-size: 15px; margin-bottom: 8px; }
.error-placeholder p { font-size: 13px; line-height: 1.7; }
@media (max-width: 640px) {
  .preview-shell { flex-direction: column; }
  .preview-sidebar { width: auto; border-right: 0; border-bottom: 1px solid #e5e7eb; }
  .preview-main { padding: 20px; }
  .workspace-header { margin: -20px -20px 20px; padding: 16px 20px; }
}
</style>
