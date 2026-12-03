import type { Timeseries } from '#/api/console/telemetry';
import type { EntityType } from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';
import type { WsHistoryQuery } from '#/types/ws';

import type { UsageInfo } from '#/api/generated/schema';

import { apiCall } from '#/api/generated/client';
import { findEntityDataByQuery } from '#/api/console/entity-query';
import { useWebsocketStore } from '#/store/websocket';

/** 首页用量汇总：形状来自 GET /api/usage 的生成声明。 */
export type Usage = UsageInfo;

export function getUsage() {
  return apiCall('get', '/api/usage');
}

/** 与 api_usage.json 中 apiUsageState 实体别名及 latest data keys 相同。 */
export async function getApiUsageState(keys: string[]) {
  const result = await findEntityDataByQuery({
    entityFilter: { type: 'apiUsageState' },
    pageLink: { page: 0, pageSize: 1 },
    latestValues: keys.map((key) => ({ type: 'TIME_SERIES', key })),
  });
  return result.data[0];
}

export interface QueueStatistics extends BaseData<EntityType.QUEUE_STATS> {
  queueName: string;
  serviceId: string;
}

export function getQueueStatistics(params: PageLink) {
  return apiCall('get', '/api/queueStats', {
    query: {
      page: params.page ?? 0,
      pageSize: params.pageSize ?? 10,
      textSearch: params.textSearch,
      sortProperty: params.sortProperty as 'createdTime' | undefined,
      sortOrder: params.sortOrder,
    },
  }) as Promise<PageData<QueueStatistics>>;
}

/** QUEUE_STATS 不支持普通遥测 HTTP 校验，使用实体历史命令。 */
export function getQueueUsageTelemetry(
  entityId: EntityId<EntityType.QUEUE_STATS>,
  historyCmd: WsHistoryQuery,
  signal?: AbortSignal,
): Promise<Timeseries> {
  return useWebsocketStore().request(
    {
      type: 'ENTITY_DATA',
      query: {
        entityFilter: { type: 'singleEntity', singleEntity: entityId },
        pageLink: { page: 0, pageSize: 1 },
      },
      historyCmd: { agg: 'NONE', interval: 0, ...historyCmd },
    },
    {
      signal,
      select(message) {
        if (message.cmdUpdateType !== 'ENTITY_DATA') return;
        const entity = message.data?.data[0] ?? message.update?.[0];
        if (entity?.timeseries) return entity.timeseries;
        if (message.data?.totalElements === 0) return {};
      },
    },
  );
}
