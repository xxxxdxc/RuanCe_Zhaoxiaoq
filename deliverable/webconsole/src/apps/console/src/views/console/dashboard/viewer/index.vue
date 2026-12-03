<script lang="ts" setup>
import { computed, onMounted, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { Page } from '@vben/common-ui';

import { Button, Select, SelectOption } from 'antdv-next';

import { getDashboardById } from '#/api/console/dashboard';
import { $t } from '#/locales';

import { resolveAlias } from './resolve';
import type {
  DashboardConfiguration,
  DashboardState,
  DashboardWidget,
  ResolvedEntity,
  WidgetLayout,
} from './types';
import {
  resolveWidgetSupport,
  UNKNOWN_WIDGET_NOTE,
} from './widget-support';
import UnsupportedWidget from './widgets/unsupported-widget.vue';

const route = useRoute();
const router = useRouter();

const dashboardId = computed(() => String(route.params.dashboardId ?? ''));
const loading = ref(true);
const error = ref('');
const title = ref('');
const config = ref<DashboardConfiguration>({});
const entitiesByAlias = ref<Record<string, ResolvedEntity[]>>({});
const stateId = ref('');
const windowMs = ref(3_600_000);
const reloadToken = ref(0);

const WINDOWS = [
  { label: 'Last 5 minutes', ms: 5 * 60 * 1000 },
  { label: 'Last 15 minutes', ms: 15 * 60 * 1000 },
  { label: 'Last hour', ms: 60 * 60 * 1000 },
  { label: 'Last 24 hours', ms: 24 * 60 * 60 * 1000 },
];

const states = computed(() => config.value.states ?? {});
const stateList = computed(() =>
  Object.entries(states.value).map(([id, state]) => {
    const rawName = (state as DashboardState).name || id;
    // State names may contain templates such as `${entityName}` that only make
    // sense with an opened entity context.
    const name = rawName.replace(/\$\{[^}]+\}/g, 'Entity');
    return { id, name };
  }),
);

const currentState = computed<DashboardState | undefined>(
  () => states.value[stateId.value],
);

const layout = computed(() => currentState.value?.layouts?.main ?? {});
const gridSettings = computed(() => layout.value.gridSettings ?? {});
const columns = computed(() => gridSettings.value.columns ?? 24);
const rowHeight = computed(() => gridSettings.value.mobileRowHeight ?? 70);

interface RenderedWidget {
  aliasId?: string;
  entities: ResolvedEntity[];
  layout: WidgetLayout;
  widget: DashboardWidget;
}

const renderedWidgets = computed<RenderedWidget[]>(() => {
  const widgets = config.value.widgets ?? {};
  const layoutWidgets = layout.value.widgets ?? {};
  return Object.entries(layoutWidgets)
    .map(([widgetId, widgetLayout]) => {
      const widget = widgets[widgetId];
      if (!widget) return null;
      const aliasId = widget.config?.datasources?.[0]?.entityAliasId;
      return {
        aliasId,
        entities: aliasId ? (entitiesByAlias.value[aliasId] ?? []) : [],
        layout: widgetLayout,
        widget,
      } as RenderedWidget;
    })
    .filter((item): item is RenderedWidget => item !== null);
});

function gridStyle(item: RenderedWidget) {
  return {
    'grid-column': `${item.layout.col + 1} / span ${item.layout.sizeX}`,
    'grid-row': `${item.layout.row + 1} / span ${item.layout.sizeY}`,
  };
}

function pickWidget(item: RenderedWidget) {
  const fqn = item.widget.typeFullFqn ?? '';
  const entry = resolveWidgetSupport(fqn);
  if (entry.support === 'none') {
    return {
      component: UnsupportedWidget,
      props: { note: entry.note, support: entry.support, typeFullFqn: fqn },
    };
  }
  if (fqn.startsWith('system.cards.entities_table')) {
    return { component: entry.component, props: { entities: item.entities } };
  }
  if (fqn.startsWith('system.time_series_chart')) {
    return {
      component: entry.component,
      props: { entities: item.entities, windowMs: windowMs.value },
    };
  }
  if (fqn.startsWith('system.alarm_widgets')) {
    return {
      component: entry.component,
      props: { entities: item.entities, windowMs: windowMs.value },
    };
  }
  if (fqn.startsWith('system.map')) {
    return { component: entry.component, props: { entities: item.entities } };
  }
  return {
    component: UnsupportedWidget,
    props: { note: UNKNOWN_WIDGET_NOTE, support: 'none', typeFullFqn: fqn },
  };
}

async function resolveAliases(configuration: DashboardConfiguration) {
  const aliases = configuration.entityAliases ?? {};
  const resolved: Record<string, ResolvedEntity[]> = {};
  const pendingStateEntities: string[] = [];
  for (const [aliasId, alias] of Object.entries(aliases)) {
    if (alias?.filter?.type === 'stateEntity') {
      pendingStateEntities.push(aliasId);
      continue;
    }
    resolved[aliasId] = await resolveAlias(alias).catch(() => []);
  }
  // A `stateEntity` alias refers to the entity a dashboard state was opened
  // with. Without that context (a plain link to the dashboard) the first entity
  // of any other alias is the most useful substitute.
  const fallback = Object.values(resolved).find((list) => list.length)?.[0];
  for (const aliasId of pendingStateEntities) {
    resolved[aliasId] = fallback ? [fallback] : [];
  }
  entitiesByAlias.value = resolved;
}

async function load() {
  loading.value = true;
  error.value = '';
  try {
    const dashboard = await getDashboardById(dashboardId.value);
    title.value = dashboard.title ?? '';
    const configuration = (dashboard.configuration ?? {}) as DashboardConfiguration;
    config.value = configuration;
    const roots = Object.entries(configuration.states ?? {}).filter(
      ([, state]) => (state as DashboardState).root,
    );
    stateId.value = roots[0]?.[0] ?? Object.keys(configuration.states ?? {})[0] ?? '';
    const dashboardWindow = configuration.timewindow?.realtime?.timewindowMs;
    if (typeof dashboardWindow === 'number' && dashboardWindow > 0) {
      windowMs.value = dashboardWindow;
    }
    await resolveAliases(configuration);
  } catch (e: any) {
    error.value = e?.message ?? String(e);
  } finally {
    loading.value = false;
  }
}

function refresh() {
  reloadToken.value += 1;
  load();
}

onMounted(load);
</script>

<template>
  <Page
    :title="title || $t('dashboard.viewer.title')"
    description=""
    auto-content-height
  >
    <div class="mb-3 flex flex-wrap items-center gap-2">
      <Button size="small" @click="router.push('/dashboards')">
        ← {{ $t('common.back') }}
      </Button>
      <div v-if="stateList.length > 1" class="flex gap-1">
        <Button
          v-for="state in stateList"
          :key="state.id"
          size="small"
          :type="state.id === stateId ? 'primary' : 'default'"
          @click="stateId = state.id"
        >
          {{ state.name }}
        </Button>
      </div>
      <Select
        v-model:value="windowMs"
        class="w-48"
        size="small"
        @change="refresh"
      >
        <SelectOption v-for="option in WINDOWS" :key="option.ms" :value="option.ms">
          {{ option.label }}
        </SelectOption>
      </Select>
      <Button size="small" @click="refresh">↻</Button>
      <Button
        size="small"
        @click="router.push({ name: 'DashboardDesigner', params: { dashboardId } })"
      >
        Edit layout
      </Button>
    </div>

    <div v-if="loading" class="p-4 text-sm opacity-60">…</div>
    <div v-else-if="error" class="p-4 text-sm text-red-500">{{ error }}</div>
    <div
      v-else
      class="min-h-[400px] w-full rounded"
      :style="{
        backgroundColor: gridSettings.backgroundColor || '#eeeeee',
        color: gridSettings.color || undefined,
        display: 'grid',
        gap: `${gridSettings.margin ?? 10}px`,
        gridAutoRows: `${rowHeight}px`,
        gridTemplateColumns: `repeat(${columns}, minmax(0, 1fr))`,
        padding: `${gridSettings.margin ?? 10}px`,
      }"
    >
      <div
        v-for="item in renderedWidgets"
        :key="`${item.widget.id}-${reloadToken}`"
        :style="gridStyle(item)"
      >
        <component
          :is="pickWidget(item).component"
          v-bind="pickWidget(item).props"
          :config="item.widget.config"
          :type-full-fqn="item.widget.typeFullFqn"
        />
      </div>
    </div>
  </Page>
</template>
