import type { EntityId } from '#/types/console';

import { apiCall } from '#/api/generated/client';
import { RelationDirection, RelationTypeGroup } from '#/enums';

export interface EntityRelation {
  from: EntityId;
  to: EntityId;
  type: string;
  typeGroup: RelationTypeGroup;
  additionalInfo?: unknown;
  version?: number;
}

export interface EntityRelationInfo extends EntityRelation {
  fromName?: string;
  toName?: string;
}

/**
 * Relations (EntityRelationController).
 *
 * The parameter-discriminated v1 routes (`GET /relations/info?fromId=...`,
 * `DELETE /relation`) are `@Hidden` in the server, so they do not exist as far as
 * the OpenAPI document is concerned. These calls use the published variants, which
 * take the same arguments: the `/from|to/{type}/{id}` sub-paths and `/v2/relation`.
 */
export function getRelations(entityId: EntityId, direction: RelationDirection) {
  const params = { relationTypeGroup: RelationTypeGroup.COMMON };
  // Two literal paths instead of one interpolated prefix: the drift check matches
  // literals, and the two published handlers are distinct routes anyway.
  if (direction === RelationDirection.FROM) {
    return apiCall('get', '/api/relations/info/from/{fromType}/{fromId}', {
      params: { fromId: entityId.id, fromType: String(entityId.entityType) },
      query: params,
    }) as Promise<EntityRelationInfo[]>;
  }
  return apiCall('get', '/api/relations/info/to/{toType}/{toId}', {
    params: { toId: entityId.id, toType: String(entityId.entityType) },
    query: params,
  }) as Promise<EntityRelationInfo[]>;
}

export function saveRelation(relation: EntityRelation) {
  return apiCall('post', '/api/v2/relation', {
    body: relation as never,
  }) as Promise<EntityRelation>;
}

export function deleteRelation(relation: EntityRelation): Promise<void> {
  return apiCall('delete', '/api/v2/relation', {
    query: {
      fromId: relation.from.id,
      fromType: relation.from.entityType,
      toId: relation.to.id,
      toType: relation.to.entityType,
      relationType: relation.type,
      relationTypeGroup: relation.typeGroup,
    } as never,
  }) as unknown as Promise<void>;
}

export function getRelationKey(relation: EntityRelation) {
  return JSON.stringify([
    relation.from.entityType,
    relation.from.id,
    relation.to.entityType,
    relation.to.id,
    relation.typeGroup,
    relation.type,
  ]);
}

export async function deleteRelations(records: EntityRelation[]) {
  const results = await Promise.allSettled(
    records.map((record) => deleteRelation(record)),
  );
  const deletedIds: string[] = [];
  const failedIds: string[] = [];
  results.forEach((result, index) => {
    const record = records[index];
    if (record)
      (result.status === 'fulfilled' ? deletedIds : failedIds).push(
        getRelationKey(record),
      );
  });
  return { deletedIds, failedIds };
}
