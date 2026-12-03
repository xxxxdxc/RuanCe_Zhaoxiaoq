/**
 * 资产配置接口(TENANT_ADMIN)
 * 契约参考:后端 AssetProfileController.java
 * 注:资产配置下拉摘要(AssetProfileInfo/getAssetProfileInfos)在 api/xy/asset.ts。
 */
import type { EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';

import { apiCall } from '#/api/generated/client';

/** 资产配置实体(org.sconnect.server.common.data.asset.AssetProfile) */
export interface AssetProfile extends BaseData<EntityType.ASSET_PROFILE> {
  default?: boolean;
  defaultDashboardId?: EntityId<EntityType.DASHBOARD> | null;
  defaultEdgeRuleChainId?: EntityId<EntityType.RULE_CHAIN> | null;
  defaultQueueName?: null | string;
  defaultRuleChainId?: EntityId<EntityType.RULE_CHAIN> | null;
  description?: string;
  image?: null | string;
  name: string;
  tenantId?: EntityId<EntityType.TENANT>;
}

/** 资产配置分页列表(GET /api/assetProfiles) */
export function getAssetProfiles(pageLink: PageLink) {
  return apiCall('get', '/api/assetProfiles', {
    query: { ...pageLink },
  }) as Promise<PageData<AssetProfile>>;
}

/** 资产配置详情(GET /api/assetProfile/{assetProfileId}) */
export function getAssetProfileById(assetProfileId: string) {
  return apiCall('get', '/api/assetProfile/{assetProfileId}', {
    params: { assetProfileId },
  }) as Promise<AssetProfile>;
}

/** 保存资产配置(POST /api/assetProfile,带 id 为更新) */
export function saveAssetProfile(assetProfile: AssetProfile) {
  return apiCall('post', '/api/assetProfile', {
    body: assetProfile as never,
  }) as Promise<AssetProfile>;
}

/** 删除资产配置(DELETE /api/assetProfile/{assetProfileId}) */
export function deleteAssetProfile(assetProfileId: string): Promise<void> {
  return apiCall('delete', '/api/assetProfile/{assetProfileId}', {
    params: { assetProfileId },
  });
}

/** 设为默认资产配置(POST /api/assetProfile/{assetProfileId}/default) */
export function setDefaultAssetProfile(assetProfileId: string) {
  return apiCall('post', '/api/assetProfile/{assetProfileId}/default', {
    params: { assetProfileId },
  }) as Promise<AssetProfile>;
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteAssetProfiles(assetProfileIds: string[]) {
  const ids = [...new Set(assetProfileIds)];
  const results = await Promise.allSettled(
    ids.map((id) => deleteAssetProfile(id)),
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
