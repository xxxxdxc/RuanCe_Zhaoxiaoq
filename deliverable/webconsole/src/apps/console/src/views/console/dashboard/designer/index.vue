<script lang="ts" setup>
/**
 * Dashboard designer.
 *
 * The viewer only renders; this page edits the stored configuration and saves it
 * back through `POST /api/dashboard`. It deliberately edits the configuration in
 * place (`configuration.widgets` plus the per-state layout under
 * `states[id].layouts.main.widgets`) so a dashboard created by another tool keeps
 * every key this editor does not know about.
 */
import type {
  DashboardConfiguration,
  DashboardState,
  DashboardWidget,
  WidgetLayout,
} from '../viewer/types';

import { computed, onMounted, reactive, ref } from 'vue';
import { useRoute, useRouter } from 'vue-router';

import { IconifyIcon } from '@vben/icons';

import { Button, Input, InputNumber, message, Select } from 'antdv-next';

import { getDashboardById, saveDashboard } from '#/api/console/dashboard';

import { WIDGET_SUPPORT } from '../viewer/widget-support';

defineOptions({ name: 'DashboardDesigner' });

/**
 * The palette is derived from the widget support registry, so a widget can only
 * be added once the viewer can also render it.
 */
function paletteItems() {
  return WIDGET_SUPPORT.filter((entry) => entry.addable).map((entry) => ({
    defaultKeys: entry.defaultKeys,
    description: entry.note,
    sizeX: entry.defaultSize.sizeX,
    sizeY: entry.defaultSize.sizeY,
    title: entry.label,
    typeFullFqn: entry.typeFullFqn,
  }));
}

type PaletteItem = ReturnType<typeof paletteItems>[number];

const PALETTE = computed(paletteItems);

const route = useRoute();
const router = useRouter();

const dashboardId = computed(() => String(route.params.dashboardId ?? ''));
const loading = ref(true);
const error = ref('');
const saving = ref(false);
const title = ref('');
const version = ref<number | undefined>();
const stateId = ref('');
const selectedId = ref('');
const config = ref<DashboardConfiguration>({});
const canvas = ref<HTMLElement>();
const drag = reactive({ active: false, kind: '' as 'move' | 'resize' | '', startX: 0, startY: 0, col: 0, row: 0, sizeX: 0, sizeY: 0 });

const states = computed(() => config.value.states ?? {});
const stateList = computed(() =>
  Object.entries(states.value).map(([id, state]) => ({
    id,
    name: (state as DashboardState).name?.replace(/\$\{[^}]+\}/g, 'Entity') || id,
  })),
);
const currentState = computed<DashboardState | undefined>(() => states.value[stateId.value]);
const layout = computed(() => currentState.value?.layouts?.main ?? {});
const gridSettings = computed(() => layout.value.gridSettings ?? {});
const columns = computed(() => gridSettings.value.columns ?? 24);
const rowHeight = computed(() => gridSettings.value.mobileRowHeight ?? 70);
const margin = computed(() => gridSettings.value.margin ?? 10);
const aliasOptions = computed(() =>
  Object.entries(config.value.entityAliases ?? {}).map(([id, alias]) => ({
    label: alias.alias || id,
    value: id,
  })),
);

const widgets = computed(() => config.value.widgets ?? {});
const layoutWidgets = computed(() => layout.value.widgets ?? {});

const placed = computed(() =>
  Object.entries(layoutWidgets.value)
    .map(([id, position]) => {
      const widget = widgets.value[id];
      return widget ? { id, position, widget } : undefined;
    })
    .filter((item): item is { id: string; position: WidgetLayout; widget: DashboardWidget } => Boolean(item)),
);

const selected = computed(() =>
  placed.value.find((item) => item.id === selectedId.value),
);
const selectedKeys = computed(() => selected.value?.widget.config?.datasources?.[0]?.dataKeys ?? []);

function gridStyle(position: WidgetLayout) {
  return {
    gridColumn: `${position.col + 1} / span ${position.sizeX}`,
    gridRow: `${position.row + 1} / span ${position.sizeY}`,
  };
}

function cellWidth() {
  const width = canvas.value?.clientWidth ?? 0;
  return width > 0 ? width / columns.value : 0;
}

function onPointerDown(event: PointerEvent, item: { id: string; position: WidgetLayout }, kind: 'move' | 'resize') {
  selectedId.value = item.id;
  drag.active = true;
  drag.kind = kind;
  drag.startX = event.clientX;
  drag.startY = event.clientY;
  drag.col = item.position.col;
  drag.row = item.position.row;
  drag.sizeX = item.position.sizeX;
  drag.sizeY = item.position.sizeY;
  (event.target as HTMLElement).setPointerCapture?.(event.pointerId);
  event.preventDefault();
}

function onPointerMove(event: PointerEvent) {
  if (!drag.active || !selectedId.value) return;
  const cw = cellWidth();
  const stepX = cw > 0 ? Math.round((event.clientX - drag.startX) / cw) : 0;
  const stepY = Math.round((event.clientY - drag.startY) / (rowHeight.value + margin.value));
  const position = layoutWidgets.value[selectedId.value];
  if (!position) return;
  if (drag.kind === 'move') {
    position.col = clamp(drag.col + stepX, 0, columns.value - position.sizeX);
    position.row = Math.max(0, drag.row + stepY);
  } else {
    position.sizeX = clamp(drag.sizeX + stepX, 1, columns.value - position.col);
    position.sizeY = Math.max(1, drag.sizeY + stepY);
  }
}

function onPointerUp() {
  drag.active = false;
  drag.kind = '';
}

function clamp(value: number, min: number, max: number) {
  return Math.min(max, Math.max(min, value));
}

function nextRow() {
  return placed.value.reduce((max, item) => Math.max(max, item.position.row + item.position.sizeY), 0);
}

function addWidget(item: PaletteItem) {
  const aliasId = aliasOptions.value[0]?.value;
  const id = `widget-${crypto.randomUUID()}`;
  config.value.widgets = config.value.widgets ?? {};
  config.value.widgets[id] = {
    config: {
      datasources: [
        {
          dataKeys: item.defaultKeys.map((name) => ({ name, type: 'timeseries' })),
          entityAliasId: aliasId,
        },
      ],
      showTitle: true,
      title: item.title,
    },
    id,
    typeFullFqn: item.typeFullFqn,
  };
  const state = states.value[stateId.value];
  if (state) {
    state.layouts = state.layouts ?? {};
    state.layouts.main = state.layouts.main ?? {};
    state.layouts.main.widgets = state.layouts.main.widgets ?? {};
    state.layouts.main.widgets[id] = {
      col: 0,
      row: nextRow(),
      sizeX: item.sizeX,
      sizeY: item.sizeY,
    };
  }
  selectedId.value = id;
}

function removeSelected() {
  const id = selectedId.value;
  if (!id) return;
  delete config.value.widgets?.[id];
  for (const state of Object.values(states.value)) {
    delete state.layouts?.main?.widgets?.[id];
  }
  selectedId.value = '';
}

function setAlias(aliasId: string) {
  const datasource = selected.value?.widget.config?.datasources?.[0];
  if (!datasource) return;
  datasource.entityAliasId = aliasId;
}

function setKey(index: number, field: 'name' | 'units' | 'decimals', value: string | number | undefined) {
  const datasource = selected.value?.widget.config?.datasources?.[0];
  const key = datasource?.dataKeys?.[index];
  if (!key) return;
  if (field === 'decimals') {
    key.decimals = value === null || value === undefined || value === '' ? undefined : Number(value);
  } else if (field === 'units') {
    key.units = String(value ?? '');
  } else {
    key.name = String(value ?? '');
  }
}

function addKey() {
  const datasource = selected.value?.widget.config?.datasources?.[0];
  if (!datasource) return;
  datasource.dataKeys = datasource.dataKeys ?? [];
  datasource.dataKeys.push({ name: 'newKey', type: 'timeseries' });
}

function removeKey(index: number) {
  selected.value?.widget.config?.datasources?.[0]?.dataKeys?.splice(index, 1);
}

async function save() {
  if (!currentState.value) {
    message.warning('This dashboard has no state to edit');
    return;
  }
  saving.value = true;
  try {
    await saveDashboard({
      configuration: config.value,
      id: { entityType: 'DASHBOARD', id: dashboardId.value } as any,
      title: title.value,
      version: version.value,
    });
    message.success('Dashboard saved');
    await router.push({ name: 'DashboardViewer', params: { dashboardId: dashboardId.value } });
  } catch (e: any) {
    message.error(e?.message ?? 'Could not save the dashboard');
  } finally {
    saving.value = false;
  }
}

onMounted(async () => {
  try {
    const dashboard = await getDashboardById(dashboardId.value);
    title.value = dashboard.title ?? '';
    version.value = dashboard.version;
    config.value = (dashboard.configuration ?? {}) as DashboardConfiguration;
    const roots = Object.entries(states.value).filter(([, state]) => state.root);
    stateId.value = roots[0]?.[0] ?? Object.keys(states.value)[0] ?? '';
  } catch (e: any) {
    error.value = e?.message ?? String(e);
  } finally {
    loading.value = false;
  }
});
</script>

<template>
  <div class="flex h-full min-h-0 flex-col gap-2 p-2">
    <div class="flex flex-wrap items-center gap-2">
      <Button size="small" @click="router.push({ name: 'DashboardViewer', params: { dashboardId } })">
        <template #icon><IconifyIcon icon="lucide:arrow-left" /></template>
        Back
      </Button>
      <Input v-model:value="title" class="w-64" placeholder="Dashboard title" />
      <Select
        v-if="stateList.length"
        v-model:value="stateId"
        class="w-48"
        :options="stateList.map((state) => ({ label: state.name, value: state.id }))"
      />
      <span class="text-xs opacity-60">{{ placed.length }} widget(s)</span>
      <div class="flex-1"></div>
      <Button type="primary" size="small" :loading="saving" @click="save">Save</Button>
    </div>

    <div v-if="loading" class="p-4 text-sm opacity-60">…</div>
    <div v-else-if="error" class="p-4 text-sm text-red-500">{{ error }}</div>
    <div v-else class="flex min-h-0 flex-1 gap-2">
      <div class="flex w-40 shrink-0 flex-col gap-1">
        <div class="text-xs font-medium uppercase opacity-60">Widgets</div>
        <button
          v-for="item in PALETTE"
          :key="item.typeFullFqn"
          class="rounded border p-2 text-left text-xs hover:bg-black/5"
          :title="item.description"
          @click="addWidget(item)"
        >
          <IconifyIcon icon="lucide:plus-square" class="mr-1 inline" />
          {{ item.title }}
        </button>
      </div>

      <div
        ref="canvas"
        class="min-h-[400px] flex-1 overflow-auto rounded"
        :style="{
          backgroundColor: gridSettings.backgroundColor || '#eeeeee',
          display: 'grid',
          gap: `${margin}px`,
          gridAutoRows: `${rowHeight}px`,
          gridTemplateColumns: `repeat(${columns}, minmax(0, 1fr))`,
          padding: `${margin}px`,
        }"
        @pointermove="onPointerMove"
        @pointerup="onPointerUp"
        @pointerleave="onPointerUp"
      >
        <div
          v-for="item in placed"
          :key="item.id"
          class="relative flex flex-col overflow-hidden rounded bg-white/90 shadow-sm ring-1 ring-black/10"
          :class="item.id === selectedId ? 'outline outline-2 outline-blue-500' : ''"
          :style="gridStyle(item.position)"
          @pointerdown="selectedId = item.id"
        >
          <div
            class="flex cursor-move items-center gap-1 border-b bg-black/5 px-2 py-1 text-xs"
            @pointerdown.stop="onPointerDown($event, item, 'move')"
          >
            <IconifyIcon icon="lucide:grip-vertical" />
            <span class="truncate">{{ item.widget.config?.title || item.id }}</span>
          </div>
          <div class="flex-1 px-2 py-1 text-[11px] opacity-70">
            {{ item.widget.typeFullFqn }}
          </div>
          <div
            class="absolute right-0 bottom-0 h-3 w-3 cursor-nwse-resize bg-blue-500/60"
            title="Resize"
            @pointerdown.stop="onPointerDown($event, item, 'resize')"
          ></div>
        </div>
      </div>

      <div class="flex w-64 shrink-0 flex-col gap-2 overflow-auto rounded border p-2">
        <template v-if="selected">
          <div class="text-xs font-medium uppercase opacity-60">Selected widget</div>
          <label class="flex flex-col gap-1 text-xs">
            Title
            <Input
              v-model:value="selected.widget.config!.title"
              size="small"
              placeholder="Widget title"
            />
          </label>
          <label class="flex flex-col gap-1 text-xs">
            Entity alias
            <Select
              class="w-full"
              size="small"
              :options="aliasOptions"
              :value="selected.widget.config?.datasources?.[0]?.entityAliasId"
              @change="(value) => setAlias(String(value))"
            />
          </label>
          <div class="grid grid-cols-2 gap-2 text-xs">
            <label class="flex flex-col gap-1">
              Columns
              <InputNumber
                v-model:value="selected.position.sizeX"
                :min="1"
                :max="columns - selected.position.col"
                size="small"
              />
            </label>
            <label class="flex flex-col gap-1">
              Rows
              <InputNumber v-model:value="selected.position.sizeY" :min="1" size="small" />
            </label>
          </div>
          <div class="flex items-center justify-between text-xs">
            <span class="font-medium">Data keys</span>
            <Button size="small" type="link" @click="addKey">Add</Button>
          </div>
          <div
            v-for="(key, index) in selectedKeys"
            :key="index"
            class="flex items-start gap-1"
          >
            <div class="flex flex-1 flex-col gap-1">
              <Input
                :value="key.name"
                size="small"
                placeholder="key"
                @change="(event) => setKey(index, 'name', (event.target as HTMLInputElement).value)"
              />
              <div class="flex gap-1">
                <Input
                  :value="key.units"
                  size="small"
                  placeholder="units"
                  @change="(event) => setKey(index, 'units', (event.target as HTMLInputElement).value)"
                />
                <InputNumber
                  :value="key.decimals"
                  :min="0"
                  :max="6"
                  size="small"
                  placeholder="dec"
                  @change="(value) => setKey(index, 'decimals', value as number)"
                />
              </div>
            </div>
            <Button size="small" danger type="text" @click="removeKey(index)">
              <template #icon><IconifyIcon icon="lucide:trash-2" /></template>
            </Button>
          </div>
          <Button size="small" danger @click="removeSelected">Delete widget</Button>
        </template>
        <p v-else class="text-xs opacity-60">
          Select a widget on the canvas to edit it, or add one from the list on the left.
          Drag the header to move a widget, drag the blue corner to resize it.
        </p>
      </div>
    </div>
  </div>
</template>
