<script setup lang="ts">
import type { ActionColumn, BasicColumn } from '#/adapter/table';
import type {
  Converter,
  Integration,
  IntegrationType,
} from '#/api/console/integration';

import { computed, onMounted, reactive, ref, watch } from 'vue';

import { confirm } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { formatDateTime } from '@vben/utils';

import {
  Button,
  Input,
  message,
  Modal,
  Select,
  Switch,
} from 'antdv-next';

import { BasicTable, useTable } from '#/adapter/table';
import {
  deleteIntegration,
  getConverters,
  getIntegrations,
  integrationTypes,
  saveIntegration,
} from '#/api/console/integration';
import { EntityType } from '#/enums';

defineOptions({ name: 'IntegrationList' });

// The integration executor is the process that serves the webhook paths. It runs
// next to the core in the local topology, so the URL has to be configurable per
// installation instead of being derived from the console origin.
const executorUrl =
  import.meta.env.VITE_INTEGRATION_EXECUTOR_URL ?? 'http://localhost:8091';

const searchInfo = reactive({ searchText: '' });

const editorVisible = ref(false);
const editorSaving = ref(false);
const converterOptions = ref<Converter[]>([]);

// The dialog edits a flat draft and only builds the REST payload on submit, so
// the configuration object keeps the shape the executor expects.
const draft = reactive({
  allowCreateDevicesOrAssets: true,
  converterId: '' as string,
  deviceName: '',
  deviceType: 'default',
  enabled: true,
  id: '' as string,
  name: '',
  routingKey: '',
  type: 'HTTP' as IntegrationType,
});

const editing = computed(() => Boolean(draft.id));

function webhookUrl(record: { routingKey: string; type: string }) {
  const path = record.type === 'HTTP' ? 'http' : record.type.toLowerCase();
  return `${executorUrl}/api/v1/integrations/${path}/${record.routingKey}`;
}

const columns = computed<BasicColumn<Integration>[]>(() => [
  {
    title: 'Name',
    dataIndex: 'name',
    key: 'name',
    minWidth: 160,
  },
  {
    title: 'Type',
    dataIndex: 'type',
    key: 'type',
    width: 130,
  },
  {
    title: 'Routing key',
    dataIndex: 'routingKey',
    key: 'routingKey',
    minWidth: 160,
  },
  {
    title: 'Enabled',
    dataIndex: 'enabled',
    key: 'enabled',
    width: 100,
    slot: 'enabled',
  },
  {
    title: 'Created',
    dataIndex: 'createdTime',
    key: 'createdTime',
    width: 190,
    sorter: true,
    customRender: ({ value }) => (value ? formatDateTime(value) : ''),
  },
]);

const actionColumn: ActionColumn<Integration> = {
  width: 160,
  actionProps: (record) => ({
    class: '[&_button>span]:sr-only',
    actions: [
      {
        key: 'edit',
        icon: 'lucide:square-pen',
        text: 'Edit',
        tooltip: 'Edit',
        onClick: () => openEditor(record),
      },
      {
        key: 'copy',
        icon: 'lucide:link',
        text: 'Copy webhook URL',
        tooltip: 'Copy webhook URL',
        onClick: () => copyWebhook(record),
      },
      {
        key: 'delete',
        icon: 'lucide:trash-2',
        danger: true,
        text: 'Delete',
        tooltip: 'Delete',
        onClick: () => handleDelete(record),
      },
    ],
  }),
};

const [registerTable, { reload }] = useTable<Integration>({
  api: (params) => getIntegrations(params),
  columns,
  actionColumn,
  searchInfo,
  rowKey: (record) => record.id?.id ?? '',
  tableSetting: { redo: true, size: true, setting: true },
});

watch(() => searchInfo.searchText, () => reload({ page: 1 }));

onMounted(async () => {
  converterOptions.value = await getConverters('UPLINK');
});

function openEditor(record?: Integration) {
  const metadata = record?.configuration?.metadata ?? {};
  Object.assign(draft, {
    id: record?.id?.id ?? '',
    name: record?.name ?? '',
    type: record?.type ?? 'HTTP',
    routingKey: record?.routingKey ?? '',
    enabled: record?.enabled ?? true,
    allowCreateDevicesOrAssets: record?.allowCreateDevicesOrAssets ?? true,
    converterId: record?.defaultConverterId?.id ?? '',
    deviceName: metadata.deviceName ?? '',
    deviceType: metadata.deviceType ?? 'default',
  });
  editorVisible.value = true;
}

async function submit() {
  if (!draft.name || !draft.routingKey) {
    message.warning('Name and routing key are required');
    return;
  }
  editorSaving.value = true;
  try {
    const payload: Integration = {
      name: draft.name,
      type: draft.type,
      routingKey: draft.routingKey,
      enabled: draft.enabled,
      // `remote` is not part of the form: it marks an integration hosted by an
      // external peer over gRPC and is owned by that peer's session. The core
      // normalises it on save, so the console leaves it alone.
      allowCreateDevicesOrAssets: draft.allowCreateDevicesOrAssets,
      version: 1,
      configuration: {
        type: draft.type,
        metadata: {
          deviceName: draft.deviceName,
          deviceType: draft.deviceType,
        },
      },
    };
    if (draft.converterId) {
      payload.defaultConverterId = {
        entityType: EntityType.CONVERTER,
        id: draft.converterId,
      };
    }
    if (draft.id) {
      payload.id = { entityType: EntityType.INTEGRATION, id: draft.id };
    }
    await saveIntegration(payload);
    message.success(editing.value ? 'Integration updated' : 'Integration created');
    editorVisible.value = false;
    await reload();
  } finally {
    editorSaving.value = false;
  }
}

function copyWebhook(record: Integration) {
  const url = webhookUrl(record);
  if (navigator.clipboard) {
    navigator.clipboard.writeText(url).then(
      () => message.success('Webhook URL copied'),
      () => message.warning(url),
    );
  } else {
    message.info(url);
  }
}

function handleDelete(record: Integration) {
  const id = record.id?.id;
  if (!id) return;
  return confirm({
    title: 'Delete integration',
    content: `Delete the integration "${record.name}"? The routing key stops accepting data.`,
    icon: 'error',
    confirmButtonProps: { variant: 'destructive' },
    async beforeClose({ isConfirm }) {
      if (!isConfirm) return true;
      try {
        await deleteIntegration(id);
        message.success('Integration deleted');
        await reload();
        return true;
      } catch {
        return false;
      }
    },
  });
}
</script>

<template>
  <div class="flex h-full min-h-0 min-w-0 flex-col overflow-hidden">
    <BasicTable class="h-full min-h-0" @register="registerTable">
      <template #query>
        <Input
          v-model:value="searchInfo.searchText"
          allow-clear
          aria-label="Search"
          placeholder="Search integrations"
          class="w-full sm:w-64"
        />
      </template>
      <template #toolbar>
        <Button type="primary" @click="openEditor()">
          <template #icon><IconifyIcon icon="lucide:plus" /></template>
          Add integration
        </Button>
      </template>
      <template #enabled="{ record }">
        <Switch :checked="record.enabled" :aria-label="'Enabled'" disabled />
      </template>
    </BasicTable>

    <Modal
      v-model:open="editorVisible"
      :confirm-loading="editorSaving"
      :title="editing ? 'Edit integration' : 'Add integration'"
      @ok="submit"
    >
      <div class="flex flex-col gap-4 py-2">
        <label class="flex flex-col gap-1">
          <span class="text-sm">Name</span>
          <Input v-model:value="draft.name" placeholder="HTTP Probe" />
        </label>
        <label class="flex flex-col gap-1">
          <span class="text-sm">Type</span>
          <Select
            v-model:value="draft.type"
            :options="integrationTypes.map((value) => ({ label: value, value }))"
          />
        </label>
        <label class="flex flex-col gap-1">
          <span class="text-sm">Routing key</span>
          <Input v-model:value="draft.routingKey" placeholder="http-probe" />
        </label>
        <label class="flex flex-col gap-1">
          <span class="text-sm">Uplink converter</span>
          <Select
            v-model:value="draft.converterId"
            allow-clear
            :options="
              converterOptions.map((c) => ({ label: c.name, value: c.id?.id ?? '' }))
            "
            placeholder="Required"
          />
        </label>
        <label class="flex flex-col gap-1">
          <span class="text-sm">Device name passed to the converter</span>
          <Input
            v-model:value="draft.deviceName"
            placeholder="HTTP Probe Device"
          />
        </label>
        <label class="flex flex-col gap-1">
          <span class="text-sm">Device type</span>
          <Input v-model:value="draft.deviceType" placeholder="default" />
        </label>
        <p class="text-xs opacity-70">
          The webhook URL is
          <code>{{ webhookUrl(draft) }}</code>
        </p>
      </div>
    </Modal>
  </div>
</template>
