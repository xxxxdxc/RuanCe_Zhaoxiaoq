/**
 * 图片库接口(SYS_ADMIN / TENANT_ADMIN)
 * 契约参考:后端 ImageController.java
 *
 * 图片本质是 resourceType=IMAGE 的资源,资源实体类型集中定义于 resource.ts,
 * 作用域统一用 #/enums 的 ResourceScope;此处仅以图片语义再导出删除结果。
 */
import type {
  ResourceExportData,
  ScResourceDeleteResult,
  ScResourceInfo,
} from '#/api/console/resource';
import type { ResourceScope } from '#/enums';
import type { PageData } from '#/types/console';

import { apiCall, apiDownload, apiMultipart } from '#/api/generated/client';
import { getResourceInfoById } from '#/api/console/resource';
import { SYS_TENANT_ID } from '#/constants';
import { $t } from '#/locales';

export type {
  ResourceExportData,
  ScResourceDeleteResult,
  ScResourceInfo,
} from '#/api/console/resource';

/** 图片子类型(资源子类型中与图片相关的两种) */
export type ImageSubType = 'IMAGE' | 'SCADA_SYMBOL';

/** 图片描述符(org.sconnect.server.common.data.ImageDescriptor) */
export interface ImageDescriptor {
  etag?: string;
  height?: number;
  mediaType?: string;
  previewDescriptor?: ImageDescriptor;
  size?: number;
  width?: number;
}

/** 图片分页查询参数 */
export interface ImageQuery {
  includeSystemImages?: boolean;
  imageSubType?: ImageSubType;
  page: number;
  pageSize: number;
  sortOrder?: 'ASC' | 'DESC';
  sortProperty?: string;
  textSearch?: string;
}

/** 图片分页列表(GET /api/images) */
export function getImages(params: ImageQuery) {
  return apiCall('get', '/api/images', { query: params }) as Promise<
    PageData<ScResourceInfo>
  >;
}

/** 图片信息(GET /api/images/{type}/{resourceKey}/info) */
export function getImageInfo(type: ResourceScope, resourceKey: string) {
  return apiCall('get', '/api/images/{type}/{key}/info', {
    params: { key: resourceKey, type },
  }) as Promise<ScResourceInfo>;
}

/** 上传新图片(POST /api/image,multipart) */
export function uploadImage(
  file: Blob | File,
  title?: string,
  imageSubType: ImageSubType = 'IMAGE',
) {
  return apiMultipart('post', '/api/image', {
    fields: { file, imageSubType, title },
  }) as Promise<ScResourceInfo>;
}

/** 替换图片文件(PUT /api/images/{type}/{resourceKey},multipart) */
export function updateImage(
  type: ResourceScope,
  resourceKey: string,
  file: Blob | File,
) {
  return apiMultipart('put', '/api/images/{type}/{key}', {
    params: { key: resourceKey, type },
    fields: { file },
  }) as Promise<ScResourceInfo>;
}

/** 更新图片信息/标题(PUT /api/images/{type}/{resourceKey}/info) */
export function updateImageInfo(
  type: ResourceScope,
  resourceKey: string,
  data: ScResourceInfo,
) {
  return apiCall('put', '/api/images/{type}/{key}/info', {
    params: { key: resourceKey, type },
    body: data as never,
  }) as Promise<ScResourceInfo>;
}

/** 切换图片公共状态(PUT /api/images/{type}/{resourceKey}/public/{isPublic}) */
export function updateImagePublicStatus(
  type: ResourceScope,
  resourceKey: string,
  isPublic: boolean,
) {
  return apiCall('put', '/api/images/{type}/{key}/public/{isPublic}', {
    params: { isPublic, key: resourceKey, type },
  }) as Promise<ScResourceInfo>;
}

/**
 * 删除图片(DELETE /api/images/{type}/{key})。
 * 图片被引用时后端返回 400 + references,需自行处理(强制删除),故跳过全局错误提示。
 */
export function deleteImage(
  type: ResourceScope,
  resourceKey: string,
  force = false,
) {
  // skipErrorHandler is honoured by the shared error interceptor.
  return apiCall('delete', '/api/images/{type}/{key}', {
    params: { key: resourceKey, type },
    query: { force },
    skipErrorHandler: true,
  }) as Promise<ScResourceDeleteResult>;
}

/** 通过资源 ID 获取图片作用域和资源键，再执行普通删除。 */
export async function deleteImageById(imageId: string): Promise<void> {
  const resource = await getResourceInfoById(imageId);
  const scope =
    !resource.tenantId?.id || resource.tenantId.id === SYS_TENANT_ID
      ? 'system'
      : 'tenant';
  try {
    const result = await deleteImage(scope, resource.resourceKey);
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

/** 导出图片为 JSON(GET /api/images/{type}/{resourceKey}/export) */
export function exportImage(type: ResourceScope, resourceKey: string) {
  return apiCall('get', '/api/images/{type}/{key}/export', {
    params: { key: resourceKey, type },
  }) as Promise<ResourceExportData>;
}

/** 导入图片(PUT /api/image/import) */
export function importImage(data: ResourceExportData) {
  return apiCall('put', '/api/image/import', {
    body: data as never,
  }) as Promise<ScResourceInfo>;
}

/** 下载图片原图为 Blob(GET /api/images/{type}/{resourceKey}) */
export function downloadImage(type: ResourceScope, resourceKey: string) {
  return apiDownload('get', '/api/images/{type}/{key}', {
    params: { key: resourceKey, type },
  });
}

/** 下载图片预览为 Blob(GET /api/images/{type}/{resourceKey}/preview) */
export function downloadImagePreview(type: ResourceScope, resourceKey: string) {
  return apiDownload('get', '/api/images/{type}/{key}/preview', {
    params: { key: resourceKey, type },
  });
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteImages(imageIds: string[]) {
  const ids = [...new Set(imageIds)];
  const results = await Promise.allSettled(
    ids.map((id) => deleteImageById(id)),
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
