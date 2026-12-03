/**
 * 设备配置接口(TENANT_ADMIN)
 * 契约参考:后端 DeviceProfileController.java
 * 注:设备配置下拉摘要(DeviceProfileInfo/getDeviceProfileInfos)在 api/xy/device.ts。
 */
import type { EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';
import { apiCall } from '#/api/generated/client';

/** 设备配置实体(org.sconnect.server.common.data.DeviceProfile) */
export interface DeviceProfile extends BaseData<EntityType.DEVICE_PROFILE> {
  default?: boolean;
  defaultDashboardId?: EntityId<EntityType.DASHBOARD> | null;
  defaultEdgeRuleChainId?: EntityId<EntityType.RULE_CHAIN> | null;
  defaultQueueName?: null | string;
  defaultRuleChainId?: EntityId<EntityType.RULE_CHAIN> | null;
  description?: string;
  image?: null | string;
  name: string;
  /** 配置数据(transport/provision/alarms 等),详见 DeviceProfileData */
  profileData?: Record<string, any>;
  provisionDeviceKey?: null | string;
  /** 配置策略(DISABLED/ALLOW_CREATE_NEW_DEVICES/CHECK_PRE_PROVISIONED_DEVICES) */
  provisionType?: string;
  tenantId?: EntityId<EntityType.TENANT>;
  /** 传输类型(DEFAULT/MQTT/COAP/LWM2M/SNMP) */
  transportType?: string;
  /** 配置类型,目前恒为 DEFAULT */
  type?: string;
}

/** 设备配置摘要(DeviceProfileInfo,下拉选择用) */
export interface DeviceProfileInfo {
  defaultDashboardId?: EntityId<EntityType.DASHBOARD>;
  id: EntityId<EntityType.DEVICE_PROFILE>;
  image?: string;
  name: string;
  tenantId?: EntityId<EntityType.TENANT>;
  transportType?: string;
  type?: string;
}

/** 设备配置分页列表(GET /api/deviceProfiles) */
export function getDeviceProfiles(pageLink: PageLink) {
  return apiCall('get', '/api/deviceProfiles', {
    query: { ...pageLink },
  }) as Promise<PageData<DeviceProfile>>;
}

/** 设备配置详情(GET /api/deviceProfile/{deviceProfileId}) */
export function getDeviceProfileById(deviceProfileId: string) {
  return apiCall('get', '/api/deviceProfile/{deviceProfileId}', {
    params: { deviceProfileId },
  }) as Promise<DeviceProfile>;
}

/** 导出时内嵌图片，便于导入到其他租户。 */
export function exportDeviceProfile(deviceProfileId: string) {
  return apiCall('get', '/api/deviceProfile/{deviceProfileId}', {
    params: { deviceProfileId },
    query: { inlineImages: true },
  }) as Promise<DeviceProfile>;
}

/** 保存设备配置(POST /api/deviceProfile,带 id 为更新) */
export function saveDeviceProfile(deviceProfile: DeviceProfile) {
  return apiCall('post', '/api/deviceProfile', {
    body: deviceProfile as never,
  }) as Promise<DeviceProfile>;
}

/** 删除设备配置(DELETE /api/deviceProfile/{deviceProfileId}) */
export function deleteDeviceProfile(deviceProfileId: string): Promise<void> {
  return apiCall('delete', '/api/deviceProfile/{deviceProfileId}', {
    params: { deviceProfileId },
  });
}

/** 设为默认设备配置(POST /api/deviceProfile/{deviceProfileId}/default) */
export function setDefaultDeviceProfile(deviceProfileId: string) {
  return apiCall('post', '/api/deviceProfile/{deviceProfileId}/default', {
    params: { deviceProfileId },
  }) as Promise<DeviceProfile>;
}

/** 设备配置下拉分页(GET /api/deviceProfileInfos) */
export function getDeviceProfileInfos(pageLink: PageLink) {
  return apiCall('get', '/api/deviceProfileInfos', {
    query: { ...pageLink },
  }) as Promise<PageData<DeviceProfileInfo>>;
}

/** 设备配置摘要（租户管理员和客户用户均可读取）。 */
export function getDeviceProfileInfoById(deviceProfileId: string) {
  return apiCall('get', '/api/deviceProfileInfo/{deviceProfileId}', {
    params: { deviceProfileId },
  }) as Promise<DeviceProfileInfo>;
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteDeviceProfiles(deviceProfileIds: string[]) {
  const ids = [...new Set(deviceProfileIds)];
  const results = await Promise.allSettled(
    ids.map((id) => deleteDeviceProfile(id)),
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
