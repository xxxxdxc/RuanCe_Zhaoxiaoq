import type { EntityType, OtaPackageType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';

import { apiCall, apiDownload, apiMultipart } from '#/api/generated/client';

export interface OtaPackageInfo extends Omit<
  BaseData<EntityType.OTA_PACKAGE>,
  'version'
> {
  title: string;
  version: string;
  type: OtaPackageType;
  tag?: string;
  tenantId?: EntityId<EntityType.TENANT>;
  deviceProfileId?: EntityId<EntityType.DEVICE_PROFILE>;
  hasData?: boolean;
  url?: string;
  fileName?: string;
  dataSize?: number;
  contentType?: string;
  checksumAlgorithm?: string;
  checksum?: string;
  additionalInfo?: { [key: string]: unknown; description?: string };
}

export const checksumAlgorithms = [
  'MD5',
  'SHA256',
  'SHA384',
  'SHA512',
  'CRC32',
  'MURMUR3_32',
  'MURMUR3_128',
];

export function getOtaPackages(params: PageLink) {
  return apiCall('get', '/api/otaPackages', {
    query: {
      page: params.page,
      pageSize: params.pageSize,
      sortOrder: params.sortOrder,
      // The endpoint pins these nine sort keys.
      sortProperty: params.sortProperty as
        | 'checksum'
        | 'createdTime'
        | 'dataSize'
        | 'fileName'
        | 'tag'
        | 'title'
        | 'type'
        | 'url'
        | 'version'
        | undefined,
      textSearch: params.textSearch,
    },
  }) as Promise<PageData<OtaPackageInfo>>;
}

export function getOtaPackageInfo(id: string) {
  return apiCall('get', '/api/otaPackage/info/{otaPackageId}', {
    params: { otaPackageId: id },
  }) as Promise<OtaPackageInfo>;
}

export function saveOtaPackageInfo(data: OtaPackageInfo) {
  return apiCall('post', '/api/otaPackage', {
    body: data as never,
  }) as Promise<OtaPackageInfo>;
}

/**
 * 上传文件体(POST /api/otaPackage/{otaPackageId})。文档把请求体声明成表单，
 * 校验和算法既是必填的查询参数，也不在这个请求的 JSON 体里。
 */
export function uploadOtaPackageFile(
  id: string,
  file: File,
  checksumAlgorithm: string,
  checksum?: string,
) {
  return apiMultipart('post', '/api/otaPackage/{otaPackageId}', {
    fields: { file },
    params: { otaPackageId: id },
    query: {
      checksumAlgorithm: checksumAlgorithm as never,
      ...(checksum ? { checksum } : {}),
    },
  }) as Promise<OtaPackageInfo>;
}

export function downloadOtaPackage(id: string) {
  return apiDownload('get', '/api/otaPackage/{otaPackageId}/download', {
    params: { otaPackageId: id },
  });
}

export async function deleteOtaPackage(id: string): Promise<void> {
  await apiCall('delete', '/api/otaPackage/{otaPackageId}', {
    params: { otaPackageId: id },
  });
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteOtaPackages(otaPackageIds: string[]) {
  const ids = [...new Set(otaPackageIds)];
  const results = await Promise.allSettled(
    ids.map((id) => deleteOtaPackage(id)),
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
