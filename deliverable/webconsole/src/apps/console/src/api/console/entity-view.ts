/**
 * 实体视图接口
 * 契约参考:后端 EntityViewController.java
 */
import type { EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';
import { apiCall } from '#/api/generated/client';

/** 暴露的遥测 / 属性键集合(TelemetryEntityView) */
export interface TelemetryEntityView {
  attributes?: {
    /** 客户端属性 */
    cs?: string[];
    /** 共享属性 */
    sh?: string[];
    /** 服务端属性 */
    ss?: string[];
  };
  timeseries?: string[];
}

/** 实体视图实体(org.sconnect.server.common.data.EntityView) */
export interface EntityView extends BaseData<EntityType.ENTITY_VIEW> {
  additionalInfo?: {
    [key: string]: any;
    description?: string;
  };
  customerId?: EntityId<EntityType.CUSTOMER>;
  endTimeMs?: number;
  /** 关联的目标实体(设备或资产) */
  entityId?: EntityId<EntityType.ASSET | EntityType.DEVICE>;
  keys?: TelemetryEntityView;
  name: string;
  startTimeMs?: number;
  tenantId?: EntityId<EntityType.TENANT>;
  type: string;
}

/** 实体视图信息(EntityViewInfo extends EntityView,列表展示用) */
export interface EntityViewInfo extends EntityView {
  customerIsPublic?: boolean;
  customerTitle?: string;
}

/** 实体子类型(EntitySubtype),用于类型下拉 */
export interface EntitySubtype {
  entityType: EntityType;
  tenantId?: EntityId<EntityType.TENANT>;
  type: string;
}

/**
 * 租户实体视图分页列表(GET /api/entityViewInfos/all)
 *
 * 控制器发布的路径是 /entityViewInfos/all；/tenant/entityViewInfos 不存在。
 */
export function getTenantEntityViewInfos(
  pageLink: PageLink,
  params?: { type?: string },
) {
  return apiCall('get', '/api/entityViewInfos/all', {
    query: { ...pageLink, ...params },
  }) as Promise<PageData<EntityViewInfo>>;
}

/** 客户实体视图分页列表(GET /api/customer/{customerId}/entityViewInfos) */
export function getCustomerEntityViewInfos(
  customerId: string,
  pageLink: PageLink,
  params?: { type?: string },
) {
  return apiCall('get', '/api/customer/{customerId}/entityViewInfos', {
    params: { customerId },
    query: { ...pageLink, ...params },
  }) as Promise<PageData<EntityViewInfo>>;
}

/** 实体视图详情(GET /api/entityView/{entityViewId}) */
export function getEntityViewById(entityViewId: string) {
  return apiCall('get', '/api/entityView/{entityViewId}', {
    params: { entityViewId },
  }) as Promise<EntityView>;
}

/** 实体视图信息详情(GET /api/entityView/info/{entityViewId}) */
export function getEntityViewInfoById(entityViewId: string) {
  return apiCall('get', '/api/entityView/info/{entityViewId}', {
    params: { entityViewId },
  }) as Promise<EntityViewInfo>;
}

/** 保存实体视图(POST /api/entityView,带 id 为更新) */
export function saveEntityView(entityView: EntityView) {
  return apiCall('post', '/api/entityView', {
    body: entityView as never,
  }) as Promise<EntityView>;
}

/** 删除实体视图(DELETE /api/entityView/{entityViewId}) */
export function deleteEntityView(entityViewId: string): Promise<void> {
  return apiCall('delete', '/api/entityView/{entityViewId}', {
    params: { entityViewId },
  });
}

/** 分配实体视图给客户(POST /api/customer/{customerId}/entityView/{entityViewId}) */
export function assignEntityViewToCustomer(
  customerId: string,
  entityViewId: string,
) {
  return apiCall(
    'post',
    '/api/customer/{customerId}/entityView/{entityViewId}',
    { params: { customerId, entityViewId } },
  ) as Promise<EntityView>;
}

/** 取消分配(DELETE /api/customer/entityView/{entityViewId}) */
export function unassignEntityViewFromCustomer(entityViewId: string) {
  return apiCall('delete', '/api/customer/entityView/{entityViewId}', {
    params: { entityViewId },
  }) as Promise<EntityView>;
}

/** 将实体视图分配给公共客户。 */
export function makeEntityViewPublic(entityViewId: string) {
  return apiCall('post', '/api/customer/public/entityView/{entityViewId}', {
    params: { entityViewId },
  }) as Promise<EntityView>;
}

/** 实体视图类型列表(GET /api/entityView/types) */
export function getEntityViewTypes() {
  return apiCall('get', '/api/entityView/types') as Promise<EntitySubtype[]>;
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteEntityViews(entityViewIds: string[]) {
  const ids = [...new Set(entityViewIds)];
  const results = await Promise.allSettled(
    ids.map((id) => deleteEntityView(id)),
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
