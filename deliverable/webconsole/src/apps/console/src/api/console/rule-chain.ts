/**
 * 规则链接口(TENANT_ADMIN)
 * 契约参考:后端 RuleChainController.java
 */
import type { EntityType } from '#/enums';
import type {
  BaseData,
  EntityDebugSettings,
  EntityId,
  PageData,
  PageLink,
} from '#/types/console';

import { apiCall } from '#/api/generated/client';

/** 规则链实体(org.sconnect.server.common.data.rule.RuleChain) */
export interface RuleChain extends BaseData<EntityType.RULE_CHAIN> {
  additionalInfo?: {
    [key: string]: any;
    description?: string;
  };
  /** 节点与连线另存于 RuleChainMetaData,此处仅占位 */
  configuration?: Record<string, any>;
  debugMode?: boolean;
  firstRuleNodeId?: EntityId<EntityType.RULE_NODE>;
  name: string;
  root?: boolean;
  tenantId?: EntityId<EntityType.TENANT>;
  /** 规则链类型(CORE / EDGE) */
  type?: string;
}

export type RuleNodeCategory =
  | 'ACTION'
  | 'ENRICHMENT'
  | 'EXTERNAL'
  | 'FILTER'
  | 'FLOW'
  | 'TRANSFORMATION';

export interface RuleNodeDescriptor {
  clazz: string;
  name: string;
  type: RuleNodeCategory;
  configurationVersion: number;
  clusteringMode?: 'ENABLED' | 'SINGLETON' | 'USER_PREFERENCE';
  configurationDescriptor: {
    nodeDefinition: {
      defaultConfiguration: Record<string, any>;
      description?: string;
      details?: string;
      icon?: string;
      iconUrl?: string;
      inEnabled: boolean;
      outEnabled: boolean;
      customRelations: boolean;
      relationTypes: string[];
      deprecated?: boolean;
      ruleChainNode?: boolean;
    };
  };
}

export interface RuleNode extends BaseData<EntityType.RULE_NODE> {
  name: string;
  type: string;
  ruleChainId?: EntityId<EntityType.RULE_CHAIN>;
  configuration: Record<string, any>;
  configurationVersion: number;
  debugMode?: boolean;
  debugSettings?: EntityDebugSettings | null;
  singletonMode?: boolean;
  queueName?: string;
  additionalInfo?: {
    [key: string]: any;
    description?: string;
    layoutX?: number;
    layoutY?: number;
  };
}

export interface RuleNodeConnection {
  fromIndex: number;
  toIndex: number;
  type: string;
}

export interface RuleChainConnection {
  fromIndex: number;
  targetRuleChainId: EntityId<EntityType.RULE_CHAIN>;
  type: string;
  additionalInfo?: Record<string, any>;
}

export interface RuleChainMetaData {
  ruleChainId: EntityId<EntityType.RULE_CHAIN>;
  version?: number;
  firstNodeIndex: null | number;
  nodes: RuleNode[];
  connections: null | RuleNodeConnection[];
  ruleChainConnections: null | RuleChainConnection[];
}

export function getRuleChainMetaData(id: string) {
  return apiCall('get', '/api/ruleChain/{ruleChainId}/metadata', {
    params: { ruleChainId: id },
  }) as Promise<RuleChainMetaData>;
}

export function saveRuleChainMetaData(
  metadata: RuleChainMetaData,
  updateRelated = true,
) {
  return apiCall('post', '/api/ruleChain/metadata', {
    body: metadata as never,
    query: { updateRelated },
  }) as Promise<RuleChainMetaData>;
}

export function getRuleNodeDescriptors(ruleChainType: 'CORE' | 'EDGE') {
  return apiCall('get', '/api/components', {
    query: {
      componentTypes: [
        'FILTER',
        'ENRICHMENT',
        'TRANSFORMATION',
        'ACTION',
        'EXTERNAL',
        'FLOW',
      ],
      ruleChainType,
    },
    paramsSerializer: { indexes: null },
  }) as Promise<RuleNodeDescriptor[]>;
}

export function testRuleNodeScript(
  body: {
    script: string;
    scriptType: string;
    argNames: string[];
    msg: string;
    metadata: Record<string, string>;
    msgType: string;
  },
  scriptLang: 'JS' | 'TBEL',
  signal?: AbortSignal,
) {
  return apiCall('post', '/api/ruleChain/testScript', {
    query: { scriptLang },
    body: body as never,
    signal,
    skipErrorHandler: !!signal,
  }) as Promise<{ error?: string; output?: string }>;
}

export function getRuleNodeDebugInput(id: string, signal?: AbortSignal) {
  return apiCall('get', '/api/ruleNode/{ruleNodeId}/debugIn', {
    params: { ruleNodeId: id },
    signal,
    skipErrorHandler: !!signal,
  }) as Promise<null | {
    data?: string;
    metadata?: string;
    msgType?: string;
  }>;
}

/** 规则链分页列表(GET /api/ruleChains,type 默认 CORE) */
export function getRuleChains(
  pageLink: PageLink,
  type: 'CORE' | 'EDGE' = 'CORE',
) {
  return apiCall('get', '/api/ruleChains', {
    query: { ...pageLink, type },
  }) as Promise<PageData<RuleChain>>;
}

/** 规则链详情(GET /api/ruleChain/{ruleChainId}) */
export function getRuleChainById(ruleChainId: string) {
  return apiCall('get', '/api/ruleChain/{ruleChainId}', {
    params: { ruleChainId },
  }) as Promise<RuleChain>;
}

/** 保存规则链(POST /api/ruleChain,带 id 为更新) */
export function saveRuleChain(ruleChain: RuleChain) {
  return apiCall('post', '/api/ruleChain', {
    body: ruleChain as never,
  }) as Promise<RuleChain>;
}

/** 删除规则链(DELETE /api/ruleChain/{ruleChainId}) */
export async function deleteRuleChain(ruleChainId: string): Promise<void> {
  await apiCall('delete', '/api/ruleChain/{ruleChainId}', {
    params: { ruleChainId },
  });
}

/** 设为根规则链(POST /api/ruleChain/{ruleChainId}/root) */
export function setRootRuleChain(ruleChainId: string) {
  return apiCall('post', '/api/ruleChain/{ruleChainId}/root', {
    params: { ruleChainId },
  }) as Promise<RuleChain>;
}

/** Edge 根规则链模板：仅用于新建 Edge，不修改 CORE 根规则链。 */
export function setEdgeTemplateRootRuleChain(ruleChainId: string) {
  return apiCall('post', '/api/ruleChain/{ruleChainId}/edgeTemplateRoot', {
    params: { ruleChainId },
  }) as Promise<RuleChain>;
}

export function getAutoAssignToEdgeRuleChains() {
  return apiCall('get', '/api/ruleChain/autoAssignToEdgeRuleChains') as Promise<
    RuleChain[]
  >;
}

export function setAutoAssignToEdgeRuleChain(ruleChainId: string) {
  return apiCall('post', '/api/ruleChain/{ruleChainId}/autoAssignToEdge', {
    params: { ruleChainId },
  }) as Promise<RuleChain>;
}

export function unsetAutoAssignToEdgeRuleChain(ruleChainId: string) {
  return apiCall('delete', '/api/ruleChain/{ruleChainId}/autoAssignToEdge', {
    params: { ruleChainId },
  }) as Promise<RuleChain>;
}

/** 逐项删除并返回失败 ID，供列表仅重试失败项。 */
export async function deleteRuleChains(ruleChainIds: string[]) {
  const ids = [...new Set(ruleChainIds)];
  const results = await Promise.allSettled(
    ids.map((id) => deleteRuleChain(id)),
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
