<script lang="ts" setup>
import { onMounted, onScopeDispose, ref, watch } from 'vue';

import { getAttributes, getLatestTimeseries } from '#/api/console/telemetry';
import { $t } from '#/locales';
import { useWebsocketStore } from '#/store/websocket';

import { formatValue, isActiveValue } from '../resolve';
import type { DataKey, ResolvedEntity, WidgetConfig } from '../types';
import WidgetFrame from '../widget-frame.vue';

const props = defineProps<{
  config?: WidgetConfig;
  entities: ResolvedEntity[];
}>();

interface Row {
  active?: boolean;
  name: string;
  values: Record<string, string>;
}

const loading = ref(false);
const rows = ref<Row[]>([]);
const error = ref('');
const keys = ref<DataKey[]>([]);

const websocket = useWebsocketStore();
let stops: (() => void)[] = [];

function collectKeys(): DataKey[] {
  const datasource = props.config?.datasources?.[0];
  return datasource?.dataKeys ?? [];
}

function stopSubscriptions() {
  for (const stop of stops) stop();
  stops = [];
}

/**
 * Keeps the table live: the REST call fills the first snapshot, the WebSocket
 * subscription pushes the updates for the timeseries keys of the widget.
 */
function subscribe(entity: ResolvedEntity, row: Row) {
  const timeKeys = keys.value.filter((key) => key.type !== 'attribute');
  if (!timeKeys.length) return;
  try {
    const stop = websocket.subscribe(
      {
        entityId: entity.id,
        entityType: entity.entityType,
        // Subscribing without keys mirrors the telemetry tab and keeps the
        // update stream identical for every widget on the dashboard.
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
            row.values[key.name] = ts === 0 ? '—' : formatValue(value, key);
          }
        },
      },
    );
    stops.push(stop);
  } catch (e) {
    // A closed socket leaves the snapshot in place; report instead of hiding it
    // so a broken subscription is visible in the console.
    console.warn('[dashboard] telemetry subscription failed', e);
  }
}

async function load() {
  keys.value = collectKeys();
  stopSubscriptions();
  const entities = props.entities ?? [];
  if (!entities.length || !keys.value.length) {
    rows.value = [];
    return;
  }
  loading.value = true;
  error.value = '';
  try {
    const next: Row[] = [];
    for (const entity of entities) {
      const attributeKeys = keys.value
        .filter((key) => key.type === 'attribute')
        .map((key) => key.name);
      const timeseriesKeys = keys.value
        .filter((key) => key.type !== 'attribute')
        .map((key) => key.name);

      const [attributes, latest] = await Promise.all([
        attributeKeys.length
          ? getAttributes(
              { entityType: entity.entityType, id: entity.id } as any,
              { keys: attributeKeys.join(',') } as any,
            ).catch(() => [])
          : Promise.resolve([]),
        timeseriesKeys.length
          ? getLatestTimeseries(
              { entityType: entity.entityType, id: entity.id } as any,
              { keys: timeseriesKeys.join(',') } as any,
            ).catch(() => ({}))
          : Promise.resolve({}),
      ]);

      const values: Record<string, string> = {};
      let active: boolean | undefined;
      for (const key of keys.value) {
        let raw: unknown;
        if (key.type === 'attribute') {
          const hit = (attributes as any[]).find((item) => item.key === key.name);
          raw = hit?.value;
          if (key.name === 'active') active = isActiveValue(raw);
        } else {
          const points = (latest as Record<string, { ts: number; value: any }[]>)[
            key.name
          ];
          raw = points?.[0]?.value;
        }
        values[key.name] = formatValue(raw, key);
      }
      next.push({ name: entity.name, values, active });
    }
    rows.value = next;
    // Subscribe with the reactive proxies, not with the raw objects handed to
    // the ref: writing through the raw object bypasses the proxy traps, so the
    // values arrived but the table never re-rendered.
    entities.forEach((entity, index) => {
      const row = rows.value[index];
      if (row) subscribe(entity, row);
    });
  } catch (e: any) {
    error.value = e?.message ?? String(e);
  } finally {
    loading.value = false;
  }
}

onMounted(load);
onScopeDispose(stopSubscriptions);
watch(() => [props.entities, props.config] as const, load, { deep: false });

// The WebSocket stream is the fast path: every stored value arrives as a
// subscription update. The poll is only a safety net for a missed push (dropped
// socket, a session that could not re-subscribe), so it runs far less often than
// the update rate of the devices.
const timer = setInterval(() => {
  if (!loading.value) load();
}, 60_000);
onScopeDispose(() => clearInterval(timer));
</script>

<template>
  <WidgetFrame :config="config" default-title="Entities">
    <div v-if="loading" class="p-2 text-xs opacity-60">…</div>
    <div v-else-if="error" class="p-2 text-xs text-red-500">{{ error }}</div>
    <div v-else-if="!rows.length" class="p-2 text-xs opacity-60">
      {{ $t('dashboard.viewer.noEntities') }}
    </div>
    <table v-else class="w-full text-left text-xs">
      <thead>
        <tr class="border-b">
          <th class="px-2 py-1 font-medium">{{ $t('dashboard.viewer.entity') }}</th>
          <th
            v-for="key in keys"
            :key="key.name"
            class="px-2 py-1 font-medium"
            :style="{ color: key.color }"
          >
            {{ key.label || key.name }}
          </th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.name" class="border-b last:border-0">
          <td class="px-2 py-1">
            <span
              v-if="row.active !== undefined"
              class="mr-1 inline-block"
              :class="row.active ? 'text-green-600' : 'text-red-500'"
              >●</span
            >
            {{ row.name }}
          </td>
          <td v-for="key in keys" :key="key.name" class="px-2 py-1">
            {{ row.values[key.name] }}
          </td>
        </tr>
      </tbody>
    </table>
  </WidgetFrame>
</template>
