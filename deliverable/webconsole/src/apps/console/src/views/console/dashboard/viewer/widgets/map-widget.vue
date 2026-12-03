<script lang="ts" setup>
import { onMounted, ref, watch } from 'vue';

import { getAttributes, getLatestTimeseries } from '#/api/console/telemetry';
import { $t } from '#/locales';

import type { ResolvedEntity, WidgetConfig } from '../types';
import WidgetFrame from '../widget-frame.vue';

const props = defineProps<{
  config?: WidgetConfig;
  entities: ResolvedEntity[];
}>();

interface Pin {
  entity: string;
  latitude: string;
  longitude: string;
}

const pins = ref<Pin[]>([]);
const loading = ref(false);

/** Coordinates are shared attributes on some profiles and telemetry on others. */
function coordinateKeys() {
  const keys = (props.config?.datasources?.[0]?.dataKeys ?? [])
    .map((key) => key.name)
    .filter(Boolean);
  return keys.length ? keys : ['latitude', 'longitude'];
}

async function load() {
  const entities = props.entities ?? [];
  if (!entities.length) {
    pins.value = [];
    return;
  }
  const keys = coordinateKeys();
  const wanted = keys.join(',');
  loading.value = true;
  try {
    const next: Pin[] = [];
    for (const entity of entities) {
      const id = { entityType: entity.entityType, id: entity.id } as any;
      const [attributes, timeseries] = await Promise.all([
        getAttributes(id, { keys: wanted } as any).catch(() => []),
        getLatestTimeseries(id, { keys: wanted } as any).catch(() => ({})),
      ]);
      const valueOf = (key: string) => {
        const fromAttributes = (attributes as any[]).find(
          (item) => item.key === key,
        )?.value;
        if (fromAttributes !== undefined) return fromAttributes;
        return (timeseries as any)?.[key]?.[0]?.value;
      };
      const latitude = valueOf('latitude');
      const longitude = valueOf('longitude');
      if (latitude === undefined && longitude === undefined) continue;
      next.push({
        entity: entity.name,
        latitude: latitude === undefined ? '—' : `${latitude}`,
        longitude: longitude === undefined ? '—' : `${longitude}`,
      });
    }
    pins.value = next;
  } finally {
    loading.value = false;
  }
}

onMounted(load);
watch(() => [props.entities, props.config], load, { deep: true });
</script>

<template>
  <WidgetFrame :config="config" default-title="Map">
    <div v-if="loading" class="p-2 text-xs opacity-60">…</div>
    <div v-else-if="!pins.length" class="p-2 text-xs opacity-60">
      {{ $t('dashboard.viewer.noCoordinates') }}
    </div>
    <div v-else class="flex flex-col gap-1 p-2 text-xs">
      <p class="opacity-60">{{ $t('dashboard.viewer.mapProviderNote') }}</p>
      <div
        v-for="pin in pins"
        :key="pin.entity"
        class="flex items-center justify-between rounded border px-2 py-1"
      >
        <span class="truncate">{{ pin.entity }}</span>
        <span class="font-mono opacity-80">{{ pin.latitude }}, {{ pin.longitude }}</span>
      </div>
    </div>
  </WidgetFrame>
</template>
