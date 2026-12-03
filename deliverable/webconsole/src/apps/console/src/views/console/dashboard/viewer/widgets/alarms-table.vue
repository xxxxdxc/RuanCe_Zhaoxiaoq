<script lang="ts" setup>
/**
 * Alarms table widget.
 *
 * The rows come from the `ALARM_DATA` WebSocket subscription (the same protocol the
 * platform UI uses), scoped to the entities the dashboard alias resolved to. The REST
 * load stays as a safety net: it fills the table before the socket is authenticated
 * and repeats once a minute in case a push was missed.
 */
import { onMounted, onScopeDispose, ref, watch } from 'vue';

import type {
  AlarmData,
  AlarmDataQuery,
} from '#/api/console/entity-query';

import { getAllAlarms } from '#/api/console/alarm';
import { EntityType } from '#/enums';
import { $t } from '#/locales';
import { useWebsocketStore } from '#/store/websocket';

import type { ResolvedEntity, WidgetConfig } from '../types';
import WidgetFrame from '../widget-frame.vue';

const props = defineProps<{
  config?: WidgetConfig;
  entities?: ResolvedEntity[];
  /** Dashboard time window in ms; the alarm query needs one to refresh. */
  windowMs?: number;
}>();

const PAGE_SIZE = 10;

interface Row {
  createdTime: number;
  id: string;
  originatorName: string;
  severity: string;
  status: string;
  type: string;
}

const ws = useWebsocketStore();
const rows = ref<Row[]>([]);
const loading = ref(false);
const error = ref('');
const live = ref<'error' | 'idle' | 'live' | 'loading' | 'stale'>('loading');
let unsubscribe: (() => void) | undefined;

function toRow(alarm: AlarmData): Row | undefined {
  const id = alarm.id?.id;
  if (!id) return undefined;
  const named = alarm as AlarmData & {
    originatorLabel?: string;
    originatorName?: string;
  };
  return {
    createdTime: alarm.createdTime ?? 0,
    id,
    originatorName:
      named.originatorName ?? named.originatorLabel ?? alarm.originator?.id ?? '',
    severity: alarm.severity ?? '',
    status: (alarm as { status?: string }).status ?? '',
    type: alarm.type ?? '',
  };
}

function sortAndCap(list: Row[]) {
  return [...list]
    .sort((a, b) => b.createdTime - a.createdTime)
    .slice(0, PAGE_SIZE);
}

function buildQuery(): AlarmDataQuery {
  const ids = (props.entities ?? [])
    .map((entity) => entity.id)
    .filter((id): id is string => Boolean(id));
  return {
    // Scope to the alias when it resolved, otherwise ask for the tenant's devices:
    // an entityFilter is mandatory for an ALARM_DATA subscription.
    entityFilter: ids.length
      ? {
          type: 'entityList',
          entityType: EntityType.DEVICE,
          entityList: ids,
        }
      : { type: 'entityType', entityType: EntityType.DEVICE },
    pageLink: {
      page: 0,
      pageSize: PAGE_SIZE,
      timeWindow: props.windowMs && props.windowMs > 0 ? props.windowMs : 86_400_000,
      sortOrder: {
        key: { type: 'ALARM_FIELD', key: 'createdTime' } as never,
        direction: 'DESC',
      },
    },
    // An empty list, not null: the server builds subscriptions from it.
    latestValues: [],
    alarmFields: [],
  };
}

function merge(changed: AlarmData[]) {
  const byId = new Map(rows.value.map((row) => [row.id, row]));
  for (const alarm of changed) {
    const row = toRow(alarm);
    if (row) byId.set(row.id, row);
  }
  rows.value = sortAndCap([...byId.values()]);
}

function subscribe() {
  unsubscribe?.();
  error.value = '';
  try {
    unsubscribe = ws.subscribe(
      { type: 'ALARM_DATA', query: buildQuery() },
      {
        onData(message) {
          const update = message as {
            data?: { data?: AlarmData[] };
            update?: AlarmData[];
          };
          if (update.data?.data) {
            rows.value = sortAndCap(
              update.data.data
                .map(toRow)
                .filter((row): row is Row => Boolean(row)),
            );
          }
          if (update.update?.length) merge(update.update);
          loading.value = false;
        },
        onError(cause) {
          live.value = 'error';
          error.value = cause.message;
          loading.value = false;
        },
        onStatus(status) {
          live.value = status;
        },
      },
    );
  } catch (cause) {
    live.value = 'error';
    error.value = cause instanceof Error ? cause.message : String(cause);
  }
}

async function load() {
  loading.value = true;
  try {
    const page = await getAllAlarms({
      page: 0,
      pageSize: PAGE_SIZE,
      sortOrder: 'DESC',
      sortProperty: 'createdTime',
    } as never);
    if (!rows.value.length) {
      rows.value = sortAndCap(
        (page.data ?? [])
          .map((alarm) => toRow(alarm as AlarmData))
          .filter((row): row is Row => Boolean(row)),
      );
    }
  } catch (cause) {
    if (!rows.value.length) {
      error.value = cause instanceof Error ? cause.message : String(cause);
    }
  } finally {
    loading.value = false;
  }
}

onMounted(async () => {
  await load();
  subscribe();
});

// A different alias result means a different scope, so resubscribe.
watch(() => props.entities, subscribe, { deep: true });

const timer = setInterval(() => {
  if (live.value !== 'live') load();
}, 60_000);
onScopeDispose(() => {
  clearInterval(timer);
  unsubscribe?.();
});
</script>

<template>
  <WidgetFrame :config="config" default-title="Alarms">
    <div v-if="loading" class="p-2 text-xs opacity-60">…</div>
    <div v-else-if="error" class="p-2 text-xs text-red-500">{{ error }}</div>
    <div v-else-if="!rows.length" class="p-2 text-xs opacity-60">
      {{ $t('dashboard.viewer.noAlarms') }}
    </div>
    <table v-else class="w-full text-left text-xs">
      <thead>
        <tr class="border-b">
          <th class="px-2 py-1 font-medium">{{ $t('alarm.fields.severity') }}</th>
          <th class="px-2 py-1 font-medium">{{ $t('alarm.fields.type') }}</th>
          <th class="px-2 py-1 font-medium">{{ $t('alarm.fields.status') }}</th>
          <th class="px-2 py-1 font-medium">{{ $t('alarm.fields.originator') }}</th>
          <th class="px-2 py-1 font-medium">{{ $t('alarm.fields.createdTime') }}</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in rows" :key="row.id" class="border-b last:border-0">
          <td class="px-2 py-1">{{ row.severity }}</td>
          <td class="px-2 py-1">{{ row.type }}</td>
          <td class="px-2 py-1">{{ row.status }}</td>
          <td class="px-2 py-1">{{ row.originatorName }}</td>
          <td class="px-2 py-1">
            {{ new Date(row.createdTime).toLocaleString() }}
          </td>
        </tr>
      </tbody>
    </table>
  </WidgetFrame>
</template>
