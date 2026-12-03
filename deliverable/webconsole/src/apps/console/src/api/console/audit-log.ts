/**
 * Audit log (AuditLogController).
 *
 * Responses come from the generated declarations; the query keeps the console's page
 * link plus the audit-specific filters.
 */
import type { AuditLog as GeneratedAuditLog } from '#/api/generated/schema';
import type { PageData, PageLink } from '#/types/console';

import { apiCall } from '#/api/generated/client';
import { EntityType } from '#/enums';

export type AuditLog = GeneratedAuditLog;

export interface AuditLogQuery extends PageLink {
  actionTypes?: string;
  endTime?: number;
  startTime?: number;
}

function queryOf(params: AuditLogQuery) {
  return {
    actionTypes: params.actionTypes,
    endTime: params.endTime,
    page: params.page ?? 0,
    pageSize: params.pageSize ?? 10,
    sortOrder: params.sortOrder,
    // The endpoint pins these five sort keys.
    sortProperty: params.sortProperty as
      | 'actionStatus'
      | 'actionType'
      | 'createdTime'
      | 'entityName'
      | 'entityType'
      | 'userName'
      | undefined,
    startTime: params.startTime,
    textSearch: params.textSearch,
  };
}

/** GET /api/audit/logs — the tenant or customer wide log. */
export function getAuditLogs(params: AuditLogQuery) {
  return apiCall('get', '/api/audit/logs', {
    query: queryOf(params),
  }) as Promise<PageData<AuditLog>>;
}

/** GET /api/audit/logs/entity/{entityType}/{entityId} */
export function getAuditLogsByEntityId(
  entityType: EntityType | string,
  entityId: string,
  params: AuditLogQuery,
) {
  return apiCall('get', '/api/audit/logs/entity/{entityType}/{entityId}', {
    params: { entityId, entityType: String(entityType) },
    query: queryOf(params),
  }) as Promise<PageData<AuditLog>>;
}

/** GET /api/audit/logs/user/{userId} */
export function getAuditLogsByUserId(userId: string, params: AuditLogQuery) {
  return apiCall('get', '/api/audit/logs/user/{userId}', {
    params: { userId },
    query: queryOf(params),
  }) as Promise<PageData<AuditLog>>;
}

/** GET /api/audit/logs/customer/{customerId} */
export function getAuditLogsByCustomerId(
  customerId: string,
  params: AuditLogQuery,
) {
  return apiCall('get', '/api/audit/logs/customer/{customerId}', {
    params: { customerId },
    query: queryOf(params),
  }) as Promise<PageData<AuditLog>>;
}
