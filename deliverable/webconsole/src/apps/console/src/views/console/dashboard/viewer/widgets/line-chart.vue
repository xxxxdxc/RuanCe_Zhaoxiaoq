<script lang="ts" setup>
import { computed, onMounted, onScopeDispose, ref, watch } from 'vue';

import { getTimeseries } from '#/api/console/telemetry';
import { useWebsocketStore } from '#/store/websocket';

import type { DataKey, ResolvedEntity, WidgetConfig } from '../types';
import WidgetFrame from '../widget-frame.vue';

const props = defineProps<{
  config?: WidgetConfig;
  entities: ResolvedEntity[];
  windowMs: number;
}>();

interface Series {
  color: string;
  key: string;
  label: string;
  points: { ts: number; value: number }[];
  units?: string;
}

const loading = ref(false);
const error = ref('');
const series = ref<Series[]>([]);

const websocket = useWebsocketStore();
let stops: (() => void)[] = [];

function stopSubscriptions() {
  for (const stop of stops) stop();
  stops = [];
}

/**
 * Appends the stored values the WebSocket pushes for this entity, so the chart
 * grows with the data instead of only following it on the next reload.
 */
function subscribe(entity: ResolvedEntity) {
  const timeKeys = keys.value.filter((key) => key.type !== 'attribute');
  if (!timeKeys.length) return;
  const stop = websocket.subscribe(
    {
      entityId: entity.id,
      entityType: entity.entityType,
      scope: 'LATEST_TELEMETRY',
      type: 'TIMESERIES',
    } as any,
    {
      onData: (message: any) => {
        const data = message?.data ?? {};
        for (const key of timeKeys) {
          const point = data[key.name]?.[0];
          if (!point) continue;
          const [ts, value] = point;
          const parsed = Number(value);
          if (!ts || Number.isNaN(parsed)) continue;
          const target = series.value.find((item) => item.key === key.name);
          if (!target) continue;
          target.points.push({ ts: Number(ts), value: parsed });
          const cutoff = Date.now() - props.windowMs;
          target.points = target.points.filter((item) => item.ts >= cutoff);
        }
      },
    },
  );
  stops.push(stop);
}

const keys = computed<DataKey[]>(
  () => props.config?.datasources?.[0]?.dataKeys ?? [],
);

const viewBox = { height: 240, width: 800 };
const padding = { bottom: 22, left: 46, right: 12, top: 12 };

const bounds = computed(() => {
  const all = series.value.flatMap((s) => s.points);
  if (!all.length) return null;
  const minTs = Math.min(...all.map((p) => p.ts));
  const maxTs = Math.max(...all.map((p) => p.ts));
  let minV = Math.min(...all.map((p) => p.value));
  let maxV = Math.max(...all.map((p) => p.value));
  if (minV === maxV) {
    minV -= 1;
    maxV += 1;
  }
  return { maxTs, maxV, minTs, minV };
});

function toPath(points: { ts: number; value: number }[]): string {
  const b = bounds.value;
  if (!b) return '';
  const w = viewBox.width - padding.left - padding.right;
  const h = viewBox.height - padding.top - padding.bottom;
  return points
    .map((point, index) => {
      const x =
        padding.left + ((point.ts - b.minTs) / Math.max(1, b.maxTs - b.minTs)) * w;
      const y =
        padding.top + h - ((point.value - b.minV) / (b.maxV - b.minV)) * h;
      return `${index === 0 ? 'M' : 'L'}${x.toFixed(1)},${y.toFixed(1)}`;
    })
    .join(' ');
}

function formatTick(value: number): string {
  const abs = Math.abs(value);
  if (abs >= 1000) return value.toFixed(0);
  if (abs >= 10) return value.toFixed(1);
  return value.toFixed(2);
}

function formatTime(ts: number): string {
  return new Date(ts).toLocaleTimeString();
}

async function load() {
  const entity = props.entities?.[0];
  const timeKeys = keys.value.filter((key) => key.type !== 'attribute');
  stopSubscriptions();
  if (!entity || !timeKeys.length) {
    series.value = [];
    return;
  }
  loading.value = true;
  error.value = '';
  try {
    const endTs = Date.now();
    const data = await getTimeseries(
      { entityType: entity.entityType, id: entity.id } as any,
      {
        agg: 'NONE' as any,
        endTs,
        keys: timeKeys.map((key) => key.name).join(','),
        limit: 500,
        startTs: endTs - props.windowMs,
      },
    );
    series.value = timeKeys.map((key) => ({
      color: key.color || '#2196f3',
      key: key.name,
      label: key.label || key.name,
      points: (data?.[key.name] ?? [])
        .map((point) => ({ ts: Number(point.ts), value: Number(point.value) }))
        .filter((point) => !Number.isNaN(point.value))
        .sort((a, b) => a.ts - b.ts),
      units: key.units,
    }));
    subscribe(entity);
  } catch (e: any) {
    error.value = e?.message ?? String(e);
  } finally {
    loading.value = false;
  }
}

onMounted(load);
onScopeDispose(stopSubscriptions);
watch(() => [props.entities, props.config, props.windowMs] as const, load);

// The WebSocket appends the new points; the reload only re-reads the window, so
// it runs far less often than before.
const timer = setInterval(() => {
  if (!loading.value) load();
}, 60_000);
onScopeDispose(() => clearInterval(timer));
</script>

<template>
  <WidgetFrame :config="config" default-title="Chart">
    <div v-if="loading" class="p-2 text-xs opacity-60">…</div>
    <div v-else-if="error" class="p-2 text-xs text-red-500">{{ error }}</div>
    <div
      v-else-if="!series.some((item) => item.points.length)"
      class="p-2 text-xs opacity-60"
    >
      No data in the selected window
    </div>
    <svg
      v-else
      class="h-full w-full"
      :viewBox="`0 0 ${viewBox.width} ${viewBox.height}`"
      preserveAspectRatio="xMidYMid meet"
    >
      <template v-if="bounds">
        <line
          :x1="padding.left"
          :x2="viewBox.width - padding.right"
          :y1="padding.top"
          :y2="padding.top"
          stroke="rgba(0,0,0,0.15)"
        />
        <line
          :x1="padding.left"
          :x2="viewBox.width - padding.right"
          :y1="viewBox.height - padding.bottom"
          :y2="viewBox.height - padding.bottom"
          stroke="rgba(0,0,0,0.25)"
        />
        <text
          :x="padding.left - 6"
          :y="padding.top + 4"
          font-size="10"
          text-anchor="end"
          fill="rgba(0,0,0,0.6)"
        >
          {{ formatTick(bounds.maxV) }}
        </text>
        <text
          :x="padding.left - 6"
          :y="viewBox.height - padding.bottom + 4"
          font-size="10"
          text-anchor="end"
          fill="rgba(0,0,0,0.6)"
        >
          {{ formatTick(bounds.minV) }}
        </text>
        <text
          :x="padding.left"
          :y="viewBox.height - 6"
          font-size="10"
          fill="rgba(0,0,0,0.6)"
        >
          {{ formatTime(bounds.minTs) }}
        </text>
        <text
          :x="viewBox.width - padding.right"
          :y="viewBox.height - 6"
          font-size="10"
          text-anchor="end"
          fill="rgba(0,0,0,0.6)"
        >
          {{ formatTime(bounds.maxTs) }}
        </text>
      </template>
      <path
        v-for="item in series"
        :key="item.key"
        :d="toPath(item.points)"
        fill="none"
        :stroke="item.color"
        stroke-width="2"
        stroke-linejoin="round"
      />
    </svg>
  </WidgetFrame>
</template>
