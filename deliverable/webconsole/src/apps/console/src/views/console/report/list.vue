<script lang="ts" setup>
import type { ActionColumn, BasicColumn } from '#/adapter/table';
import type { Report } from '#/api/console/report';

import { computed, onMounted, reactive, ref, watch } from 'vue';

import { confirm } from '@vben/common-ui';
import { IconifyIcon } from '@vben/icons';
import { formatDateTime } from '@vben/utils';

import {
  Button,
  Input,
  InputNumber,
  message,
  Modal,
  Select,
  Switch,
} from 'antdv-next';

import { BasicTable, useTable } from '#/adapter/table';
import {
  deleteReport,
  downloadReport,
  getReports,
  getReportTemplates,
  renderReportPreview,
  storeReport,
} from '#/api/console/report';
import {
  deleteSchedulerEvent,
  describeSchedule,
  GENERATE_REPORT,
  getScheduledReports,
  saveSchedulerEvent,
  setSchedulerEventEnabled,
  timerSchedule,
} from '#/api/console/scheduler-event';
import type {
  ScheduleUnit,
  ScheduledReport,
} from '#/api/console/scheduler-event';
import type { ScUserInfo } from '#/api/core/user';

import { useUserStore } from '@vben/stores';

import { $t } from '#/locales';

defineOptions({ name: 'ReportList' });

const userStore = useUserStore();

const searchInfo = reactive({ searchText: '' });

const templates = ref<{ format: string; label: string; value: string }[]>([]);
const selectedTemplate = ref('');
const rendering = ref(false);
const storing = ref(false);

const scheduling = ref(false);
const scheduleModalOpen = ref(false);
const scheduleForm = reactive({
  days: 30,
  interval: 1,
  name: '',
  unit: 'DAYS' as ScheduleUnit,
});
const scheduled = ref<ScheduledReport[]>([]);

const scheduleUnits = [
  { label: 'minutes', value: 'MINUTES' },
  { label: 'hours', value: 'HOURS' },
  { label: 'days', value: 'DAYS' },
];

async function loadScheduled() {
  try {
    const page = await getScheduledReports(
      { page: 0, pageSize: 100 } as never,
      {
        includeCustomers: true,
      },
    );
    scheduled.value = page.data ?? [];
  } catch {
    // The scheduler list is informational; the page keeps working without it.
  }
}

onMounted(async () => {
  await loadScheduled();
  try {
    const page = await getReportTemplates({ page: 0, pageSize: 100 } as never);
    templates.value = (page.data ?? [])
      .map((template) => ({
        format: template.format ?? 'CSV',
        label: `${template.name ?? 'Template'} (${template.format ?? '—'})`,
        value: template.id?.id ?? '',
      }))
      .filter((template) => Boolean(template.value));
  } catch {
    // The list stays empty; rendering is disabled and the banner explains why.
  }
});

async function handleRender() {
  const template = templates.value.find(
    (item) => item.value === selectedTemplate.value,
  );
  if (!template) return;
  rendering.value = true;
  try {
    await renderReportPreview(template.value, `${template.label}.csv`);
    message.success('Report rendered');
  } catch (error: any) {
    message.error(error?.message ?? 'Could not render the report');
  } finally {
    rendering.value = false;
  }
}

async function handleStore() {
  const template = templates.value.find(
    (item) => item.value === selectedTemplate.value,
  );
  if (!template) return;
  storing.value = true;
  try {
    await storeReport(
      template.value,
      `${template.label}.${template.format.toLowerCase()}`,
      template.format,
    );
    message.success('Report stored');
    await reload();
  } catch (error: any) {
    message.error(error?.message ?? 'Could not store the report');
  } finally {
    storing.value = false;
  }
}

function openScheduleModal() {
  const template = templates.value.find(
    (item) => item.value === selectedTemplate.value,
  );
  if (!template) return;
  scheduleForm.name = `${template.label} schedule`;
  scheduleModalOpen.value = true;
}

async function handleSchedule() {
  const template = templates.value.find(
    (item) => item.value === selectedTemplate.value,
  );
  if (!template) return;
  if (!scheduleForm.name.trim()) {
    message.error('Give the schedule a name');
    return;
  }
  scheduling.value = true;
  try {
    const endsOn = Date.now() + scheduleForm.days * 24 * 60 * 60 * 1000;
    // The renderer runs as a user, and ReportConfig requires one: a scheduled report
    // belongs to whoever created the schedule.
    const userId = (userStore.userInfo as null | ScUserInfo)?.scUser?.id?.id;
    if (!userId) {
      message.error('Could not resolve the current user');
      return;
    }
    await saveSchedulerEvent({
      configuration: {
        makePublic: false,
        reportTemplateId: { entityType: 'REPORT_TEMPLATE', id: template.value },
        timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
        userId: { entityType: 'USER', id: userId },
      },
      enabled: true,
      name: scheduleForm.name.trim(),
      schedule: timerSchedule(scheduleForm.interval, scheduleForm.unit, endsOn),
      type: GENERATE_REPORT,
    } as never);
    message.success('Report scheduled');
    scheduleModalOpen.value = false;
    await loadScheduled();
  } catch (error: any) {
    message.error(error?.message ?? 'Could not schedule the report');
  } finally {
    scheduling.value = false;
  }
}

async function toggleSchedule(record: ScheduledReport, enabled: boolean) {
  const id = record.id?.id;
  if (!id) return;
  try {
    await setSchedulerEventEnabled(id, enabled);
    record.enabled = enabled;
    message.success(enabled ? 'Schedule enabled' : 'Schedule paused');
  } catch (error: any) {
    message.error(error?.message ?? 'Could not change the schedule');
  }
}

async function removeSchedule(record: ScheduledReport) {
  const id = record.id?.id;
  if (!id) return;
  try {
    await deleteSchedulerEvent(id);
    scheduled.value = scheduled.value.filter((item) => item.id?.id !== id);
    message.success('Schedule deleted');
  } catch (error: any) {
    message.error(error?.message ?? 'Could not delete the schedule');
  }
}

const columns = computed<BasicColumn<Report>[]>(() => [
  { title: 'Name', dataIndex: 'name', key: 'name', minWidth: 200 },
  { title: 'Format', dataIndex: 'format', key: 'format', width: 100 },
  {
    title: 'Public',
    dataIndex: 'public',
    key: 'public',
    width: 100,
    customRender: ({ value }) => (value ? 'yes' : 'no'),
  },
  {
    title: $t('console.common.createdTime'),
    dataIndex: 'createdTime',
    key: 'createdTime',
    width: 190,
    sorter: true,
    customRender: ({ value }) => (value ? formatDateTime(value) : ''),
  },
]);

const actionColumn: ActionColumn<Report> = {
  width: 110,
  actionProps: (record) => ({
    class: '[&_button>span]:sr-only',
    actions: [
      {
        key: 'download',
        icon: 'lucide:download',
        text: 'Download',
        tooltip: 'Download',
        onClick: () => handleDownload(record),
      },
      {
        key: 'delete',
        icon: 'lucide:trash-2',
        danger: true,
        text: $t('console.common.delete'),
        tooltip: $t('console.common.delete'),
        onClick: () => handleDelete(record),
      },
    ],
  }),
};

const [registerTable, { reload }] = useTable<Report>({
  api: (params) => getReports(params),
  columns,
  actionColumn,
  searchInfo,
  rowKey: (record) => record.id?.id ?? '',
  tableSetting: { redo: true, size: true, setting: true },
});

watch(
  () => searchInfo.searchText,
  () => reload({ page: 1 }),
);

async function handleDownload(record: Report) {
  const id = record.id?.id;
  if (!id) return;
  try {
    await downloadReport(id, record.name || 'report');
  } catch (e: any) {
    message.error(e?.message ?? 'Could not download the report');
  }
}

function handleDelete(record: Report) {
  const id = record.id?.id;
  if (!id) return;
  return confirm({
    title: $t('console.common.delete'),
    content: `Delete the report "${record.name}"?`,
    icon: 'error',
    confirmButtonProps: { variant: 'destructive' },
    async beforeClose({ isConfirm }) {
      if (!isConfirm) return true;
      try {
        await deleteReport(id);
        message.success('Report deleted');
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
    <div class="border-b bg-amber-50 px-3 py-2 text-xs text-amber-800">
      “Generate report” renders a template now and downloads the document.
      “Store in list” renders it again and keeps it below. “Schedule…” creates a
      scheduler event that renders and stores the report on a repeat, exactly as
      the “Store in list” button does by hand.
    </div>
    <BasicTable class="h-full min-h-0" @register="registerTable">
      <template #query>
        <Input
          v-model:value="searchInfo.searchText"
          allow-clear
          :aria-label="$t('console.common.search')"
          :placeholder="$t('console.common.searchPlaceholder')"
          class="w-full sm:w-64"
        />
      </template>
      <template #toolbar>
        <div class="flex items-center gap-2">
          <Select
            v-model:value="selectedTemplate"
            :aria-label="'Report template'"
            :options="templates"
            class="w-full sm:w-64"
            option-filter-prop="label"
            placeholder="Report template"
            show-search
          />
          <Button
            :disabled="!selectedTemplate || rendering"
            :loading="rendering"
            @click="handleRender"
          >
            <template #icon><IconifyIcon icon="lucide:plus" /></template>
            Generate report
          </Button>
          <Button
            :disabled="!selectedTemplate || storing"
            :loading="storing"
            @click="handleStore"
          >
            <template #icon><IconifyIcon icon="lucide:save" /></template>
            Store in list
          </Button>
          <Button :disabled="!selectedTemplate" @click="openScheduleModal">
            <template #icon
              ><IconifyIcon icon="lucide:calendar-clock"
            /></template>
            Schedule…
          </Button>
        </div>
      </template>
    </BasicTable>

    <div class="border-t px-3 py-2 text-xs font-medium text-gray-600">
      Scheduled reports
    </div>
    <div class="min-h-0 overflow-auto border-t px-3 py-2">
      <div v-if="scheduled.length === 0" class="text-xs text-gray-500">
        No scheduled reports. Pick a template, then “Schedule…” to create one.
      </div>
      <div
        v-for="record in scheduled"
        v-else
        :key="record.id?.id"
        class="flex items-center gap-3 border-b py-1 text-sm last:border-b-0"
      >
        <span class="min-w-0 flex-1 truncate" :title="record.name">{{
          record.name
        }}</span>
        <span class="text-xs text-gray-500">{{
          record.templateInfo?.name
        }}</span>
        <span class="text-xs text-gray-500">
          {{ record.schedule ? describeSchedule(record.schedule as any) : '—' }}
        </span>
        <Switch
          :checked="record.enabled"
          size="small"
          @change="(checked: any) => toggleSchedule(record, Boolean(checked))"
        />
        <Button size="small" danger type="text" @click="removeSchedule(record)">
          <template #icon><IconifyIcon icon="lucide:trash-2" /></template>
        </Button>
      </div>
    </div>

    <Modal
      v-model:open="scheduleModalOpen"
      :confirm-loading="scheduling"
      title="Schedule report"
      @ok="handleSchedule"
    >
      <div class="flex flex-col gap-3 py-2">
        <label class="flex flex-col gap-1 text-xs text-gray-600">
          Name
          <Input v-model:value="scheduleForm.name" />
        </label>
        <label class="flex items-center gap-2 text-xs text-gray-600">
          Every
          <InputNumber v-model:value="scheduleForm.interval" :min="1" />
          <Select
            v-model:value="scheduleForm.unit"
            :options="scheduleUnits"
            class="w-28"
          />
        </label>
        <label class="flex items-center gap-2 text-xs text-gray-600">
          Stop after
          <InputNumber v-model:value="scheduleForm.days" :min="1" />
          days
        </label>
      </div>
    </Modal>
  </div>
</template>
