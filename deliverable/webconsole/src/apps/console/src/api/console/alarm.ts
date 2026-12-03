/**
 * 报警接口
 * 契约参考:后端 AlarmController.java
 */
import type { AlarmSeverity, EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';
import { apiCall } from '#/api/generated/client';

/** 报警受理人(AlarmAssignee) */
export interface AlarmAssignee {
  email?: string;
  firstName?: string;
  id?: EntityId<EntityType.USER>;
  lastName?: string;
}

/** 报警实体(org.sconnect.server.common.data.alarm.Alarm) */
export interface Alarm extends BaseData<EntityType.ALARM> {
  ackTs?: number;
  acknowledged?: boolean;
  assigneeId?: EntityId<EntityType.USER>;
  cleared?: boolean;
  clearTs?: number;
  customerId?: EntityId<EntityType.CUSTOMER>;
  details?: Record<string, any>;
  endTs?: number;
  originator?: EntityId;
  propagate?: boolean;
  severity: AlarmSeverity;
  startTs?: number;
  tenantId?: EntityId<EntityType.TENANT>;
  type: string;
}

/** 报警信息(AlarmInfo,列表展示用) */
export interface AlarmInfo extends Alarm {
  assignee?: AlarmAssignee;
  originatorlabel?: string;
  originatorLabel?: string;
  originatorName?: string;
}

interface AlarmQueryParams {
  startTime?: number;
  endTime?: number;
  fetchOriginator?: boolean;
  searchStatus?: string;
}

/** 全部报警分页(GET /api/alarms,租户/客户范围) */
export function getAllAlarms(pageLink: PageLink, params?: AlarmQueryParams) {
  return apiCall('get', '/api/alarms', {
    query: { ...pageLink, ...params },
  }) as Promise<PageData<AlarmInfo>>;
}

/** 指定实体报警分页(GET /api/alarm/{entityType}/{entityId}) */
export function getAlarmsByEntity(
  entityType: EntityType | string,
  entityId: string,
  pageLink: PageLink,
  params?: AlarmQueryParams,
) {
  return apiCall('get', '/api/alarm/{entityType}/{entityId}', {
    params: { entityType, entityId },
    query: { ...pageLink, ...params },
  }) as Promise<PageData<AlarmInfo>>;
}

/** 报警详情(GET /api/alarm/{alarmId}) */
export function getAlarmById(alarmId: string) {
  return apiCall('get', '/api/alarm/{alarmId}', {
    params: { alarmId },
  }) as Promise<Alarm>;
}

/** 报警信息详情(GET /api/alarm/info/{alarmId}) */
export function getAlarmInfoById(alarmId: string) {
  return apiCall('get', '/api/alarm/info/{alarmId}', {
    params: { alarmId },
  }) as Promise<AlarmInfo>;
}

export async function assignAlarm(
  alarmId: string,
  userId: string,
): Promise<void> {
  await apiCall('post', '/api/alarm/{alarmId}/assign/{assigneeId}', {
    params: { alarmId, assigneeId: userId },
  });
}

export async function unassignAlarm(alarmId: string): Promise<void> {
  await apiCall('delete', '/api/alarm/{alarmId}/assign', {
    params: { alarmId },
  });
}

/** AlarmCommentInfo；评论 ID 不属于通用实体类型。 */
export interface AlarmCommentInfo {
  id?: { id: string };
  createdTime?: number;
  alarmId?: EntityId<EntityType.ALARM>;
  userId?: EntityId<EntityType.USER>;
  firstName?: string;
  lastName?: string;
  email?: string;
  type: 'OTHER' | 'SYSTEM';
  comment: {
    text: string;
    subtype?: string;
    userName?: string;
    assigneeName?: string;
    oldSeverity?: AlarmSeverity;
    newSeverity?: AlarmSeverity;
    edited?: boolean;
    editedOn?: number;
  };
}

export function getAlarmComments(alarmId: string, pageLink: PageLink) {
  return apiCall('get', '/api/alarm/{alarmId}/comment', {
    params: { alarmId },
    query: { ...pageLink },
  }) as Promise<PageData<AlarmCommentInfo>>;
}

export function saveAlarmComment(alarmId: string, comment: AlarmCommentInfo) {
  return apiCall('post', '/api/alarm/{alarmId}/comment', {
    params: { alarmId },
    body: comment as never,
  }) as Promise<AlarmCommentInfo>;
}

export async function deleteAlarmComment(
  alarmId: string,
  commentId: string,
): Promise<void> {
  await apiCall('delete', '/api/alarm/{alarmId}/comment/{commentId}', {
    params: { alarmId, commentId },
  });
}

/** 确认报警(POST /api/alarm/{alarmId}/ack) */
export function ackAlarm(alarmId: string) {
  return apiCall('post', '/api/alarm/{alarmId}/ack', {
    params: { alarmId },
  }) as Promise<AlarmInfo>;
}

/** 清除报警(POST /api/alarm/{alarmId}/clear) */
export function clearAlarm(alarmId: string) {
  return apiCall('post', '/api/alarm/{alarmId}/clear', {
    params: { alarmId },
  }) as Promise<AlarmInfo>;
}

/** 删除报警(DELETE /api/alarm/{alarmId}) */
export function deleteAlarm(alarmId: string): Promise<boolean> {
  return apiCall('delete', '/api/alarm/{alarmId}', {
    params: { alarmId },
  }) as Promise<boolean>;
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteAlarms(alarmIds: string[]) {
  const ids = [...new Set(alarmIds)];
  const results = await Promise.allSettled(ids.map((id) => deleteAlarm(id)));
  const deletedIds: string[] = [];
  const failedIds: string[] = [];
  results.forEach((result, index) => {
    const id = ids[index];
    if (!id) return;
    (result.status === 'fulfilled' ? deletedIds : failedIds).push(id);
  });
  return { deletedIds, failedIds };
}
