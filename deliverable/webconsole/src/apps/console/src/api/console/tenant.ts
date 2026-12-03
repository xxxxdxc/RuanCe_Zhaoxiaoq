/**
 * 租户接口(SYS_ADMIN)
 * 契约参考:后端 TenantController.java
 */
import type { EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';
import { apiCall } from '#/api/generated/client';

/** 租户实体(org.sconnect.server.common.data.Tenant,继承 ContactBased) */
export interface Tenant extends BaseData<EntityType.TENANT> {
  additionalInfo?: {
    [key: string]: any;
    description?: string;
    homeDashboardHideToolbar?: boolean;
    homeDashboardId?: string;
  };
  address?: string;
  address2?: string;
  city?: string;
  country?: string;
  email?: string;
  phone?: string;
  region?: string;
  state?: string;
  tenantProfileId?: EntityId<EntityType.TENANT_PROFILE>;
  title: string;
  zip?: string;
}

/** 租户信息(TenantInfo extends Tenant,列表展示用) */
export interface TenantInfo extends Tenant {
  tenantProfileName?: string;
}

/** 租户详情(GET /api/tenant/{tenantId}) */
export function getTenantById(tenantId: string) {
  return apiCall('get', '/api/tenant/{tenantId}', {
    params: { tenantId },
  }) as Promise<Tenant>;
}

/** 租户信息详情(GET /api/tenant/info/{tenantId},含租户配置名) */
export function getTenantInfoById(tenantId: string) {
  return apiCall('get', '/api/tenant/info/{tenantId}', {
    params: { tenantId },
  }) as Promise<TenantInfo>;
}

/** 保存租户(POST /api/tenant,带 id 为更新) */
export function saveTenant(tenant: Tenant) {
  return apiCall('post', '/api/tenant', {
    body: tenant as never,
  }) as Promise<Tenant>;
}

/** 删除租户(DELETE /api/tenant/{tenantId}) */
export function deleteTenant(tenantId: string): Promise<void> {
  return apiCall('delete', '/api/tenant/{tenantId}', { params: { tenantId } });
}

/** Delete each selected tenant and report partial failures for targeted retries. */
export async function deleteTenants(tenantIds: string[]) {
  const ids = [...new Set(tenantIds)];
  const results = await Promise.allSettled(ids.map((id) => deleteTenant(id)));
  const deletedIds: string[] = [];
  const failedIds: string[] = [];
  results.forEach((result, index) => {
    const id = ids[index];
    if (!id) return;
    (result.status === 'fulfilled' ? deletedIds : failedIds).push(id);
  });
  return { deletedIds, failedIds };
}

/** 租户分页列表(GET /api/tenants) */
export function getTenants(pageLink: PageLink) {
  return apiCall('get', '/api/tenants', { query: { ...pageLink } }) as Promise<
    PageData<Tenant>
  >;
}

/** 租户信息分页列表(GET /api/tenantInfos) */
export function getTenantInfos(pageLink: PageLink) {
  return apiCall('get', '/api/tenantInfos', {
    query: { ...pageLink },
  }) as Promise<PageData<TenantInfo>>;
}

/**
 * 按 id 批量获取租户(GET /api/tenants/list?tenantIds=a,b)
 */
export function getTenantsByIds(tenantIds: string[]) {
  return apiCall('get', '/api/tenants/list', {
    query: { tenantIds },
    paramsSerializer: { indexes: null },
  }) as Promise<Tenant[]>;
}
