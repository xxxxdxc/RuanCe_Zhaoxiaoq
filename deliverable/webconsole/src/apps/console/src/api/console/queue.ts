import type {
  EntityType,
  QueueProcessingStrategyType,
  QueueSubmitStrategyType,
} from '#/enums';
import type { BaseData, EntityId, PageData, PageLink } from '#/types/console';

import { apiCall } from '#/api/generated/client';
import { QueueServiceType } from '#/enums';

export interface QueueSubmitStrategy {
  batchSize?: null | number;
  type?: QueueSubmitStrategyType;
}

export interface QueueProcessingStrategy {
  failurePercentage?: number;
  maxPauseBetweenRetries?: number;
  pauseBetweenRetries?: number;
  retries?: number;
  type?: QueueProcessingStrategyType;
}

export interface Queue extends BaseData<EntityType.QUEUE> {
  additionalInfo?: {
    [key: string]: any;
    description?: string;
    customProperties?: string;
    duplicateMsgToAllPartitions?: boolean;
  };
  consumerPerPartition?: boolean;
  name?: string;
  packProcessingTimeout?: number;
  partitions?: number;
  pollInterval?: number;
  processingStrategy?: QueueProcessingStrategy;
  submitStrategy?: QueueSubmitStrategy;
  tenantId?: EntityId<EntityType.TENANT>;
  topic?: string;
}

export interface QueueQuery extends PageLink {
  serviceType?: QueueServiceType;
}

export function getQueues(params: QueueQuery) {
  const { serviceType = QueueServiceType.SC_RULE_ENGINE, ...pageParams } =
    params;
  return apiCall('get', '/api/queues', {
    query: {
      // The document pins the four literal service types; the console enum carries the
      // same string values, so one cast at the boundary is enough.
      serviceType: serviceType as QueueServiceType & 'SC_RULE_ENGINE',
      page: pageParams.page ?? 0,
      pageSize: pageParams.pageSize ?? 10,
      sortOrder: pageParams.sortOrder,
      // The endpoint pins these three sort keys.
      sortProperty: pageParams.sortProperty as
        | 'createdTime'
        | 'name'
        | 'topic'
        | undefined,
      textSearch: pageParams.textSearch,
    },
  }) as Promise<PageData<Queue>>;
}

export function deleteQueue(queueId: string): Promise<void> {
  return apiCall('delete', '/api/queues/{queueId}', {
    params: { queueId },
  }) as Promise<void>;
}

export function getQueueById(queueId: string) {
  return apiCall('get', '/api/queues/{queueId}', {
    params: { queueId },
  }) as Promise<Queue>;
}

export function saveQueue(queue: Queue) {
  return apiCall('post', '/api/queues', {
    body: queue as never,
    query: { serviceType: QueueServiceType.SC_RULE_ENGINE as never },
  }) as Promise<Queue>;
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteQueues(queueIds: string[]) {
  const ids = [...new Set(queueIds)];
  const results = await Promise.allSettled(ids.map((id) => deleteQueue(id)));
  const deletedIds: string[] = [];
  const failedIds: string[] = [];
  results.forEach((result, index) => {
    const id = ids[index];
    if (!id) return;
    (result.status === 'fulfilled' ? deletedIds : failedIds).push(id);
  });
  return { deletedIds, failedIds };
}
