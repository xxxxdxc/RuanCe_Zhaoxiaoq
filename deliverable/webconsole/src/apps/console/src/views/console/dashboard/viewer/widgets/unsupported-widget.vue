<script lang="ts" setup>
import { computed } from 'vue';

import type { WidgetConfig } from '../types';
import WidgetFrame from '../widget-frame.vue';

const props = defineProps<{
  config?: WidgetConfig;
  note?: string;
  support?: 'degraded' | 'full' | 'none';
  typeFullFqn?: string;
}>();

const keys = computed(() =>
  (props.config?.datasources?.[0]?.dataKeys ?? []).map(
    (key) => key.label || key.name,
  ),
);
</script>

<template>
  <WidgetFrame :config="config" default-title="Widget">
    <div class="flex h-full flex-col items-center justify-center gap-1 p-2 text-center text-xs">
      <p class="opacity-70">
        The console has no renderer for this widget type yet.
      </p>
      <p class="font-mono opacity-60">{{ typeFullFqn }}</p>
      <p v-if="note" class="max-w-md opacity-60">{{ note }}</p>
      <p v-if="keys.length" class="opacity-60">
        Data keys: {{ keys.join(', ') }}
      </p>
    </div>
  </WidgetFrame>
</template>
