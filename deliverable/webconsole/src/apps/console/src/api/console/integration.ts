/**
 * Integrations (IntegrationController, ConverterController)
 *
 * An integration is a named uplink entry point: the integration executor maps a
 * routing key to a converter, and the converter turns the incoming payload into
 * platform messages.
 */
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';

import { EntityType } from '#/enums';
import { apiCall } from '#/api/generated/client';

/** 支持的集成类型(与后端 IntegrationType 一致,常用项) */
export const integrationTypes = [
  'HTTP',
  'MQTT',
  'KAFKA',
  'OPC_UA',
  'RABBITMQ',
  'APACHE_PULSAR',
  'COAP',
  'AWS_IOT',
  'AWS_SQS',
  'AWS_KINESIS',
  'AZURE_EVENT_HUB',
  'AZURE_IOT_HUB',
  'AZURE_SERVICE_BUS',
  'PUB_SUB',
  'CHIRPSTACK',
  'LORIOT',
  'PARTICLE',
  'SIGFOX',
  'THINGPARK',
  'TTN',
  'TTI',
  'TUYA',
] as const;

export type IntegrationType = (typeof integrationTypes)[number];

/** 集成配置;基础 HTTP 集成要求 metadata 里带设备信息 */
export interface IntegrationConfiguration {
  type?: string;
  metadata?: Record<string, string>;
  [key: string]: unknown;
}

/** 集成(Integration) */
export interface Integration extends BaseData<EntityType.INTEGRATION> {
  allowCreateDevicesOrAssets?: boolean;
  configuration?: IntegrationConfiguration;
  defaultConverterId?: EntityId<EntityType.CONVERTER>;
  enabled?: boolean;
  remote?: boolean;
  routingKey: string;
  type: IntegrationType;
  name: string;
}

/** 集成配置片段 */
export interface Converter {
  configuration?: Record<string, unknown>;
  id?: EntityId<EntityType.CONVERTER>;
  name: string;
  type: 'DOWNLINK' | 'UPLINK';
  version?: number;
}

/** 集成分页列表(GET /api/integrations) */
export function getIntegrations(pageLink: PageLink) {
  return apiCall('get', '/api/integrations', {
    // The document declares the paging values as strings, matching the controller.
    query: {
      ...pageLink,
      page: String(pageLink.page),
      pageSize: String(pageLink.pageSize),
    },
  }) as Promise<PageData<Integration>>;
}

/** 单个集成(GET /api/integration/{id}) */
export function getIntegration(id: string) {
  return apiCall('get', '/api/integration/{integrationId}', {
    params: { integrationId: id },
  }) as Promise<Integration>;
}

/** 创建或更新集成(POST /api/integration,带 id 即为更新) */
export function saveIntegration(integration: Integration) {
  return apiCall('post', '/api/integration', {
    body: integration as never,
  }) as Promise<Integration>;
}

/** 删除集成(DELETE /api/integration/{id}) */
export async function deleteIntegration(id: string): Promise<void> {
  await apiCall('delete', '/api/integration/{integrationId}', {
    params: { integrationId: id },
  });
}

/** 可用转换器列表(GET /api/converters) */
export async function getConverters(type: 'DOWNLINK' | 'UPLINK') {
  const page = (await apiCall('get', '/api/converters', {
    query: { pageSize: '100', page: '0' },
  })) as PageData<Converter>;
  return (page.data ?? []).filter((converter) => converter.type === type);
}
