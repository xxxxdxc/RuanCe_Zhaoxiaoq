<script lang="ts" setup>
import { computed } from 'vue';

import type { WidgetConfig } from './types';

const props = defineProps<{
  config?: WidgetConfig;
  defaultTitle?: string;
}>();

const title = computed(() => props.config?.title || props.defaultTitle || '');
const showTitle = computed(() => props.config?.showTitle !== false);
const bodyStyle = computed(() => ({
  background: props.config?.backgroundColor || '#fff',
  color: props.config?.color || 'rgba(0,0,0,0.87)',
  padding: props.config?.padding || '8px',
}));
</script>

<template>
  <section
    class="flex h-full w-full flex-col overflow-hidden rounded shadow-sm"
    :style="bodyStyle"
  >
    <header
      v-if="showTitle && title"
      class="mb-1 flex shrink-0 items-center justify-between text-sm font-medium"
    >
      <span class="truncate">{{ title }}</span>
      <slot name="actions"></slot>
    </header>
    <div class="min-h-0 flex-1 overflow-auto">
      <slot></slot>
    </div>
  </section>
</template>
