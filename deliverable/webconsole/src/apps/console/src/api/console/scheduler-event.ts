/**
 * Scheduler events (SchedulerEventController under /api) and the scheduled report
 * listing derived from them.
 *
 * A scheduled report is not its own entity: it is a scheduler event of type
 * `generateReport` whose configuration carries a `ReportConfig` (template, user,
 * timezone) and whose `schedule` says when to fire. The core submits a report job on
 * each fire, so the renderer and the storage path are the same ones `POST
 * /api/v2/report/request` uses.
 */
import type {
  PageDataScheduledReportInfo,
  SchedulerEvent,
  SchedulerEventWithCustomerInfo,
  ScheduledReportInfo,
} from '#/api/generated/schema';
import type { PageLink } from '#/types/console';

import { apiCall } from '#/api/generated/client';

export type { ScheduledReportInfo, SchedulerEvent };
export type ScheduledReport = ScheduledReportInfo;

/** `DataConstants.GENERATE_REPORT`, the event type the scheduler dispatches as a job. */
export const GENERATE_REPORT = 'generateReport';

export type ScheduleUnit = 'DAYS' | 'HOURS' | 'MINUTES';

/** The schedule object the scheduler reads: a start, a timezone and a repeat rule. */
export interface SchedulerSchedule {
  repeat?: {
    endsOn: number;
    repeatInterval: number;
    timeUnit: ScheduleUnit;
    type: 'TIMER';
  };
  startTime: number;
  timezone: string;
}

/** GET /api/schedulerEvents/all — every event of a type, without paging. */
export function getSchedulerEvents(type?: string) {
  return apiCall('get', '/api/schedulerEvents/all', {
    query: type ? { type } : undefined,
  }) as Promise<SchedulerEventWithCustomerInfo[]>;
}

/** GET /api/schedulerEvent/{schedulerEventId} */
export function getSchedulerEventById(schedulerEventId: string) {
  return apiCall('get', '/api/schedulerEvent/{schedulerEventId}', {
    params: { schedulerEventId },
  }) as Promise<SchedulerEvent>;
}

/**
 * POST /api/schedulerEvent — with an id the event is updated, without one it is
 * created. The response is the saved event, id and originator included.
 */
export function saveSchedulerEvent(event: Partial<SchedulerEvent>) {
  return apiCall('post', '/api/schedulerEvent', {
    body: event as never,
  }) as Promise<SchedulerEvent>;
}

/** PUT /api/schedulerEvent/{schedulerEventId}/enabled/{enabledValue} */
export function setSchedulerEventEnabled(
  schedulerEventId: string,
  enabled: boolean,
) {
  return apiCall(
    'put',
    '/api/schedulerEvent/{schedulerEventId}/enabled/{enabledValue}',
    { params: { enabledValue: enabled, schedulerEventId } },
  ) as Promise<SchedulerEvent>;
}

/** DELETE /api/schedulerEvent/{schedulerEventId} */
export async function deleteSchedulerEvent(
  schedulerEventId: string,
): Promise<void> {
  await apiCall('delete', '/api/schedulerEvent/{schedulerEventId}', {
    params: { schedulerEventId },
  });
}

/**
 * GET /api/scheduledReports — the scheduler events that produce reports, already
 * joined with the template, the customer and the author by the view behind it.
 */
export function getScheduledReports(
  pageLink: PageLink,
  filter: { includeCustomers?: boolean; reportTemplateId?: string } = {},
) {
  return apiCall('get', '/api/scheduledReports', {
    query: {
      page: String(pageLink.page ?? 0),
      pageSize: String(pageLink.pageSize ?? 10),
      includeCustomers: filter.includeCustomers,
      reportTemplateId: filter.reportTemplateId,
      sortOrder: pageLink.sortOrder,
      textSearch: pageLink.textSearch,
    },
  }) as Promise<PageDataScheduledReportInfo>;
}

/**
 * A repeat that starts now and stops after `endsOn`, which is what the console
 * offers: "every N minutes/hours/days until <date>".
 */
export function timerSchedule(
  interval: number,
  unit: ScheduleUnit,
  endsOn: number,
): SchedulerSchedule {
  return {
    repeat: {
      endsOn,
      repeatInterval: interval,
      timeUnit: unit,
      type: 'TIMER',
    },
    startTime: Date.now(),
    // The renderer uses this timezone; the browser knows the operator's.
    timezone: Intl.DateTimeFormat().resolvedOptions().timeZone,
  };
}

/** A one-line description of a schedule, for the list. */
export function describeSchedule(schedule: SchedulerSchedule): string {
  const repeat = schedule.repeat;
  if (!repeat) {
    return schedule.startTime
      ? `once at ${new Date(schedule.startTime).toLocaleString()}`
      : 'once';
  }
  const unit = repeat.timeUnit.toLowerCase();
  const every =
    repeat.repeatInterval === 1
      ? `every ${unit.replace(/s$/, '')}`
      : `every ${repeat.repeatInterval} ${unit}`;
  return repeat.endsOn
    ? `${every} until ${new Date(repeat.endsOn).toLocaleString()}`
    : every;
}
