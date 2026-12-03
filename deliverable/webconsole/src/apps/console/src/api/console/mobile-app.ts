import type { EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';

import { apiCall } from '#/api/generated/client';

export interface OAuth2ClientInfo extends BaseData<EntityType.OAUTH2_CLIENT> {
  title: string;
  providerName?: string;
}

export interface MobileApp extends BaseData<EntityType.MOBILE_APP> {
  pkgName: string;
  title?: string;
  platformType: 'ANDROID' | 'IOS';
  appSecret: string;
  status: 'DEPRECATED' | 'DRAFT' | 'PUBLISHED' | 'SUSPENDED';
  tenantId?: EntityId<EntityType.TENANT>;
  versionInfo?: {
    minVersion: string;
    latestVersion: string;
    minVersionReleaseNotes?: string;
    latestVersionReleaseNotes?: string;
  };
  storeInfo?: {
    storeLink: string;
    sha256CertFingerprints?: string;
    appId?: string;
  };
}

export interface MobileAppBundle extends BaseData<EntityType.MOBILE_APP_BUNDLE> {
  title: string;
  description?: string;
  tenantId?: EntityId<EntityType.TENANT>;
  androidAppId?: EntityId<EntityType.MOBILE_APP> | null;
  iosAppId?: EntityId<EntityType.MOBILE_APP> | null;
  layoutConfig?: { pages: Record<string, unknown>[] };
  oauth2Enabled: boolean;
}

export interface MobileAppBundleInfo extends MobileAppBundle {
  androidPkgName?: string;
  iosPkgName?: string;
  oauth2ClientInfos?: OAuth2ClientInfo[];
  qrCodeEnabled?: boolean;
}

export function getMobileAppBundleInfos(params: PageLink) {
  return apiCall('get', '/api/mobile/bundle/infos', {
    query: params,
  }) as Promise<PageData<MobileAppBundleInfo>>;
}

export function getMobileAppBundleInfo(id: string) {
  return apiCall('get', '/api/mobile/bundle/info/{id}', {
    params: { id },
  }) as Promise<MobileAppBundleInfo>;
}

export function saveMobileAppBundle(
  data: MobileAppBundle,
  oauth2ClientIds?: string[],
) {
  return apiCall('post', '/api/mobile/bundle', {
    body: data as never,
    query: oauth2ClientIds?.length ? { oauth2ClientIds } : undefined,
    paramsSerializer: { indexes: null },
  }) as Promise<MobileAppBundle>;
}

export function updateMobileBundleOAuth2Clients(
  id: string,
  clientIds: string[],
) {
  return apiCall('put', '/api/mobile/bundle/{id}/oauth2Clients', {
    params: { id },
    body: clientIds as never,
  });
}

export function deleteMobileAppBundle(id: string): Promise<void> {
  return apiCall('delete', '/api/mobile/bundle/{id}', { params: { id } });
}

export function getMobileApps(
  params: PageLink & { platformType?: MobileApp['platformType'] },
  platformType?: MobileApp['platformType'],
) {
  return apiCall('get', '/api/mobile/app', {
    query: { ...params, platformType: platformType ?? params.platformType },
  }) as Promise<PageData<MobileApp>>;
}

export function getMobileApp(id: string) {
  return apiCall('get', '/api/mobile/app/{id}', {
    params: { id },
  }) as Promise<MobileApp>;
}

export function saveMobileApp(data: MobileApp) {
  return apiCall('post', '/api/mobile/app', {
    body: data as never,
  }) as Promise<MobileApp>;
}

export function deleteMobileApp(id: string): Promise<void> {
  return apiCall('delete', '/api/mobile/app/{id}', { params: { id } });
}

export function getMobileOAuth2Clients(params: PageLink) {
  return apiCall('get', '/api/oauth2/client/infos', {
    query: params,
  }) as Promise<PageData<OAuth2ClientInfo>>;
}
