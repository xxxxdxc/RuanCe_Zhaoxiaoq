import type { EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';
import { apiCall } from '#/api/generated/client';

export interface Edge extends BaseData<EntityType.EDGE> {
  name: string;
  label?: string;
  type: string;
  routingKey: string;
  secret: string;
  tenantId?: EntityId<EntityType.TENANT>;
  customerId?: EntityId<EntityType.CUSTOMER>;
  rootRuleChainId?: EntityId<EntityType.RULE_CHAIN>;
  additionalInfo?: {
    [key: string]: unknown;
    description?: string;
  };
}

export interface EdgeInfo extends Edge {
  customerTitle?: string;
  customerIsPublic?: boolean;
}

/**
 * Edge 实例选项，与 ui-ngx 的 getTenantEdgeInfos 保持一致。
 *
 * 控制器发布的路径是 /edgeInfos/all（/tenant/edgeInfos 不存在，会被 /tenant/{tenantId}
 * 吞掉并报 UUID 解析错误）。
 */
export function getTenantEdgeInfos(pageLink: PageLink, type = '') {
  return apiCall('get', '/api/edgeInfos/all', {
    query: { ...pageLink, type },
  }) as Promise<PageData<EdgeInfo>>;
}

export function getEdgeById(edgeId: string) {
  return apiCall('get', '/api/edge/{edgeId}', {
    params: { edgeId },
  }) as Promise<Edge>;
}

export function saveEdge(edge: Edge) {
  return apiCall('post', '/api/edge', { body: edge as never }) as Promise<Edge>;
}

export function getEdgeTypes() {
  return apiCall('get', '/api/edge/types') as Promise<{ type: string }[]>;
}

export async function deleteEdge(edgeId: string): Promise<void> {
  await apiCall('delete', '/api/edge/{edgeId}', { params: { edgeId } });
}

export async function syncEdge(edgeId: string): Promise<void> {
  await apiCall('post', '/api/edge/sync/{edgeId}', {
    params: { edgeId },
    body: edgeId as never,
  });
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteEdges(edgeIds: string[]) {
  const ids = [...new Set(edgeIds)];
  const results = await Promise.allSettled(ids.map((id) => deleteEdge(id)));
  return {
    deletedIds: ids.filter(
      (_, index) => results[index]?.status === 'fulfilled',
    ),
    failedIds: ids.filter((_, index) => results[index]?.status === 'rejected'),
  };
}
