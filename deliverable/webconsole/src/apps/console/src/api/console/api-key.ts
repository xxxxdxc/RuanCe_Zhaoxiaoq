/**
 * ApiKeyController
 */
import type { EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';

import { apiCall } from '#/api/generated/client';

/** API 密钥信息(ApiKeyInfo) */
export interface ApiKeyInfo extends BaseData<EntityType.API_KEY> {
  description?: string;
  enabled: boolean;
  expirationTime: number; // 过期时间戳;0 表示永不过期
  tenantId?: EntityId<EntityType.TENANT>;
  userId: EntityId<EntityType.USER>;
}

/** 保存接口返回的密钥(ApiKey),value 仅在创建时返回一次 */
export interface ApiKey extends ApiKeyInfo {
  value?: string;
}

/** 用户的 API 密钥分页列表(GET /api/apiKeys/{userId}) */
export function getUserApiKeys(userId: string, pageLink: PageLink) {
  return apiCall('get', '/api/apiKeys/{userId}', {
    params: { userId },
    query: {
      page: pageLink.page,
      pageSize: pageLink.pageSize,
      sortOrder: pageLink.sortOrder,
      // The endpoint pins these four sort keys.
      sortProperty: pageLink.sortProperty as
        | 'createdTime'
        | 'description'
        | 'enabled'
        | 'expirationTime'
        | undefined,
      textSearch: pageLink.textSearch,
    },
  }) as Promise<PageData<ApiKeyInfo>>;
}

/** 创建 API 密钥(POST /api/apiKey)→ 返回含 value 的明文 token(仅此一次) */
export function saveApiKey(apiKey: ApiKeyInfo) {
  return apiCall('post', '/api/apiKey', {
    body: apiKey as never,
  }) as Promise<ApiKey>;
}

/** 更新描述(PUT /api/apiKey/{id}/description) */
export function updateApiKeyDescription(id: string, description: string) {
  return apiCall('put', '/api/apiKey/{id}/description', {
    params: { id },
    // The endpoint takes the description as a bare JSON string, not as an object.
    body: description,
    headers: { 'Content-Type': 'application/json' },
  }) as Promise<ApiKeyInfo>;
}

/** 启用/禁用(PUT /api/apiKey/{id}/enabled/{enabledValue}) */
export function enableApiKey(id: string, enabled: boolean) {
  return apiCall('put', '/api/apiKey/{id}/enabled/{enabledValue}', {
    params: { enabledValue: enabled, id },
  }) as Promise<ApiKeyInfo>;
}

/** 删除(DELETE /api/apiKey/{id}) */
export async function deleteApiKey(id: string): Promise<void> {
  await apiCall('delete', '/api/apiKey/{id}', { params: { id } });
}
