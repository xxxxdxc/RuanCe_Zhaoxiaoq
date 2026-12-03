/**
 * 资源库接口(SYS_ADMIN / TENANT_ADMIN)
 *
 * ScResource 是 SConnect 所有资源的基础实体(resourceType:LWM2M_MODEL / JKS /
 * PKCS_12 / JS_MODULE / IMAGE / DASHBOARD ...)。图片库(image.ts)与 SCADA 符号库
 * (scada-symbol.ts)只是 resourceType=IMAGE 的特例,故资源实体类型集中定义于此,
 */
import type { EntityType, ResourceSubType, ResourceType } from '#/enums';
import type { BaseData, EntityId, PageData } from '#/types/console';

import { apiCall, apiDownload, apiMultipart } from '#/api/generated/client';
import { $t } from '#/locales';

/** 资源信息(org.sconnect.server.common.data.ScResourceInfo) */
export interface ScResourceInfo extends BaseData<EntityType.SC_RESOURCE> {
  descriptor?: any;
  etag?: string;
  externalId?: EntityId<EntityType.SC_RESOURCE>;
  fileName?: string;
  /** 资源访问链接,如 /api/resource/lwm2m_model/tenant/19_1.0(只读) */
  link?: string;
  /** 与 title 相同(只读) */
  name?: string;
  /** 是否公开(Jackson 将 isPublic 序列化为 public) */
  public?: boolean;
  /** 公共访问链接,仅图片且 public=true 时非空(只读) */
  publicLink?: string;
  publicResourceKey?: string;
  resourceKey: string;
  resourceSubType?: ResourceSubType;
  resourceType?: ResourceType;
  searchText?: string;
  tenantId?: EntityId<EntityType.TENANT>;
  title?: string;
}

/** 资源完整实体(含 base64 数据,仅 deprecated 的 saveResource 用) */
export interface ScResource extends ScResourceInfo {
  data?: string;
}

/** 资源导出数据(org.sconnect.server.common.data.ResourceExportData) */
export interface ResourceExportData {
  data?: string;
  fileName?: string;
  link?: string;
  mediaType?: string;
  public?: boolean;
  publicResourceKey?: string;
  resourceKey?: string;
  subType?: ResourceSubType;
  title?: string;
  type?: string;
}

/** 删除结果(org.sconnect.server.common.data.ScResourceDeleteResult) */
export interface ScResourceDeleteResult {
  /** 阻止删除的引用实体,按实体类型分组 */
  references?: Record<string, { name?: string }[]>;
  success: boolean;
}

/** 资源分页查询参数 */
export interface ResourceQuery {
  page: number;
  pageSize: number;
  /** 资源子类型(EXTENSION / MODULE,配合 JS_MODULE 使用) */
  resourceSubType?: ResourceSubType;
  /** 资源类型;为空时后端返回除 JS_MODULE/IMAGE/DASHBOARD 外的全部 */
  resourceType?: ResourceType;
  sortOrder?: 'ASC' | 'DESC';
  sortProperty?: string;
  textSearch?: string;
}

/**
 * 资源分页列表(GET /api/resource)。
 * SYS_ADMIN 仅返回系统级资源;TENANT_ADMIN 返回租户级 + 系统级资源。
 */
export function getResources(params: ResourceQuery) {
  return apiCall('get', '/api/resource', {
    query: {
      ...params,
      // The document takes a list here; the console filters by one type at a time.
      resourceType: params.resourceType ? [params.resourceType] : undefined,
    },
  }) as Promise<PageData<ScResourceInfo>>;
}

/** 资源信息(GET /api/resource/info/{resourceId}) */
export function getResourceInfoById(resourceId: string) {
  return apiCall('get', '/api/resource/info/{resourceId}', {
    params: { resourceId },
  }) as Promise<ScResourceInfo>;
}

/**
 * 资源完整实体含 base64 数据(GET /api/resource/{resourceId})。
 */
export function getResourceById(resourceId: string) {
  return apiCall('get', '/api/resource/{resourceId}', {
    params: { resourceId },
  }) as Promise<ScResource>;
}

/** 上传新资源(POST /api/resource/upload,multipart) */
export function uploadResource(params: {
  file: Blob | File;
  resourceSubType?: ResourceSubType;
  resourceType: ResourceType;
  title?: string;
}) {
  return apiMultipart('post', '/api/resource/upload', {
    fields: {
      file: params.file,
      resourceSubType: params.resourceSubType,
      resourceType: params.resourceType,
      title: params.title,
    },
  }) as Promise<ScResourceInfo>;
}

/** 替换资源文件(PUT /api/resource/{id}/data,multipart) */
export function updateResourceData(id: string, file: Blob | File) {
  return apiMultipart('put', '/api/resource/{id}/data', {
    params: { id },
    fields: { file },
  }) as Promise<ScResourceInfo>;
}

/** 更新资源信息/标题(PUT /api/resource/{id}/info) */
export function updateResourceInfo(id: string, data: ScResourceInfo) {
  return apiCall('put', '/api/resource/{id}/info', {
    params: { id },
    body: data as never,
  }) as Promise<ScResourceInfo>;
}

/** 下载资源原始文件为 Blob(GET /api/resource/{resourceId}/download) */
export function downloadResource(resourceId: string) {
  return apiDownload('get', '/api/resource/{resourceId}/download', {
    params: { resourceId },
  });
}

/**
 * 删除资源(DELETE /api/resource/{resourceId})。
 * 资源被引用时后端返回 400 + references,需自行处理(强制删除),故跳过全局错误提示。
 */
export function deleteResource(resourceId: string, force = false) {
  return apiCall('delete', '/api/resource/{resourceId}', {
    params: { resourceId },
    query: { force },
    skipErrorHandler: true,
  }) as Promise<ScResourceDeleteResult>;
}

/** 按 ID 普通删除；被引用的资源作为删除失败返回。 */
export async function deleteResourceById(resourceId: string): Promise<void> {
  try {
    const result = await deleteResource(resourceId);
    if (result?.success === false) {
      throw new Error($t('console.common.messages.delete.resourceReferenced'));
    }
  } catch (error: any) {
    const result = (error?.response?.data ?? error) as
      | ScResourceDeleteResult
      | undefined;
    if (result?.success === false) {
      throw new Error($t('console.common.messages.delete.resourceReferenced'), {
        cause: error,
      });
    }
    throw error;
  }
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteResources(resourceIds: string[]) {
  const ids = [...new Set(resourceIds)];
  const results = await Promise.allSettled(
    ids.map((id) => deleteResourceById(id)),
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
