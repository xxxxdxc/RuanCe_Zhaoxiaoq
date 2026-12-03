/**
 * 仪表板、客户分配与首页设置接口。
 * 契约参考:DashboardController.java
 */
import type { EntityType } from '#/enums';
import type { EntityId, PageData, PageLink } from '#/types/console';
import { apiCall } from '#/api/generated/client';

/** 分配的客户摘要(ShortCustomerInfo) */
export interface ShortCustomerInfo {
  customerId?: EntityId<EntityType.CUSTOMER>;
  public?: boolean;
  title?: string;
}

/** 仪表板摘要(DashboardInfo) */
export interface DashboardInfo {
  assignedCustomers?: ShortCustomerInfo[];
  createdTime?: number;
  id: EntityId<EntityType.DASHBOARD>;
  image?: null | string;
  mobileHide?: boolean;
  mobileOrder?: null | number;
  name?: string;
  title: string;
  tenantId?: EntityId<EntityType.TENANT>;
  version?: number;
}

/** 仪表板实体(Dashboard,含完整配置 configuration) */
export interface Dashboard extends DashboardInfo {
  /** 布局/部件/实体别名等完整配置,结构复杂,编辑器另做 */
  configuration?: Record<string, any>;
}

/** 租户仪表板分页(GET /api/tenant/dashboards) */
export function getTenantDashboards(pageLink: PageLink) {
  return apiCall('get', '/api/tenant/dashboards', {
    query: { ...pageLink },
  }) as Promise<PageData<DashboardInfo>>;
}

/** 仪表板摘要详情(GET /api/dashboard/info/{dashboardId}) */
export function getDashboardInfoById(dashboardId: string) {
  return apiCall('get', '/api/dashboard/info/{dashboardId}', {
    params: { dashboardId },
  }) as Promise<DashboardInfo>;
}

/** 仪表板详情(GET /api/dashboard/{dashboardId},含完整配置) */
export function getDashboardById(dashboardId: string) {
  return apiCall('get', '/api/dashboard/{dashboardId}', {
    params: { dashboardId },
  }) as Promise<Dashboard>;
}

/** 导出完整仪表板，可同时包含图片等依赖资源。 */
export function exportDashboard(dashboardId: string, includeResources = true) {
  return apiCall('get', '/api/dashboard/{dashboardId}', {
    params: { dashboardId },
    query: { includeResources },
  }) as Promise<Dashboard>;
}

/** 保存仪表板(POST /api/dashboard,带 id 为更新;新建时无 id) */
export function saveDashboard(
  dashboard: Partial<Dashboard> & { title: string },
) {
  return apiCall('post', '/api/dashboard', {
    body: dashboard as never,
  }) as Promise<Dashboard>;
}

/** 删除仪表板(DELETE /api/dashboard/{dashboardId}) */
export function deleteDashboard(dashboardId: string): Promise<void> {
  return apiCall('delete', '/api/dashboard/{dashboardId}', {
    params: { dashboardId },
  });
}

/**
 * The legacy 3.x bulk routes (`/dashboard/{id}/customers[/add|/remove]`) are gone
 * from the core; a dashboard is now assigned per customer, so these helpers fan
 * out over the documented routes and keep the old call signatures.
 */
async function assignOne(dashboardId: string, customerId: string) {
  return apiCall('post', '/api/customer/{customerId}/dashboard/{dashboardId}', {
    params: { customerId, dashboardId },
  }) as Promise<Dashboard>;
}

async function unassignOne(dashboardId: string, customerId: string) {
  return apiCall(
    'delete',
    '/api/customer/{customerId}/dashboard/{dashboardId}',
    { params: { customerId, dashboardId } },
  ) as Promise<Dashboard>;
}

/** 追加客户分配，不影响其他已分配客户。 */
export async function addDashboardCustomers(
  dashboardId: string,
  customerIds: string[],
) {
  let dashboard: Dashboard | undefined;
  for (const customerId of [...new Set(customerIds)]) {
    dashboard = await assignOne(dashboardId, customerId);
  }
  return dashboard ?? (await getDashboardById(dashboardId));
}

/** 仅移除指定客户的分配。 */
export async function removeDashboardCustomers(
  dashboardId: string,
  customerIds: string[],
) {
  let dashboard: Dashboard | undefined;
  for (const customerId of [...new Set(customerIds)]) {
    dashboard = await unassignOne(dashboardId, customerId);
  }
  return dashboard ?? (await getDashboardById(dashboardId));
}

/** 替换仪表板的客户分配：新增缺失的，移除多余的。 */
export async function updateDashboardCustomers(
  dashboardId: string,
  customerIds: string[],
) {
  const current = await getDashboardById(dashboardId);
  const wanted = new Set(customerIds);
  const assigned = new Set(
    (current.assignedCustomers ?? [])
      .map((customer) => customer.customerId?.id)
      .filter((id): id is string => Boolean(id)),
  );
  const toAdd = [...wanted].filter((id) => !assigned.has(id));
  const toRemove = [...assigned].filter((id) => !wanted.has(id));
  let dashboard: Dashboard | undefined;
  for (const customerId of toAdd) {
    dashboard = await assignOne(dashboardId, customerId);
  }
  for (const customerId of toRemove) {
    dashboard = await unassignOne(dashboardId, customerId);
  }
  return dashboard ?? current;
}

export function makeDashboardPublic(dashboardId: string) {
  return apiCall('post', '/api/customer/public/dashboard/{dashboardId}', {
    params: { dashboardId },
  }) as Promise<Dashboard>;
}

export function makeDashboardPrivate(dashboardId: string) {
  return apiCall('delete', '/api/customer/public/dashboard/{dashboardId}', {
    params: { dashboardId },
  }) as Promise<Dashboard>;
}

/** 客户仪表板分页(GET /api/customer/{customerId}/dashboards) */
export function getCustomerDashboards(customerId: string, pageLink: PageLink) {
  return apiCall('get', '/api/customer/{customerId}/dashboards', {
    params: { customerId },
    query: { ...pageLink },
  }) as Promise<PageData<DashboardInfo>>;
}

/** 首页仪表板信息(HomeDashboardInfo) */
export interface HomeDashboardInfo {
  dashboardId?: EntityId<EntityType.DASHBOARD> | null;
  hideDashboardToolbar?: boolean;
}

/** 获取当前租户的首页仪表板设置(GET /api/tenant/dashboard/home/info,TENANT_ADMIN) */
export function getTenantHomeDashboardInfo() {
  return apiCall(
    'get',
    '/api/tenant/dashboard/home/info',
  ) as Promise<HomeDashboardInfo>;
}

/** 保存当前租户的首页仪表板设置(POST /api/tenant/dashboard/home/info,TENANT_ADMIN) */
export function setTenantHomeDashboardInfo(
  info: HomeDashboardInfo,
): Promise<void> {
  return apiCall('post', '/api/tenant/dashboard/home/info', {
    body: info as never,
  });
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteDashboards(dashboardIds: string[]) {
  const ids = [...new Set(dashboardIds)];
  const results = await Promise.allSettled(
    ids.map((id) => deleteDashboard(id)),
  );
  const deletedIds: string[] = [];
  const failedIds: string[] = [];
  results.forEach((result, index) => {
    const id = ids[index];
    if (!id) return;
    (result.status === 'fulfilled' ? deletedIds : failedIds).push(id);
  });
  return { deletedIds, failedIds };
}
