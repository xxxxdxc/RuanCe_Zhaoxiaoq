// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.rule.engine.action;

import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheLoader;
import com.google.common.cache.LoadingCache;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.AllArgsConstructor;
import lombok.Data;
import com.sconnect.rule.engine.api.ScContext;
import com.sconnect.rule.engine.api.ScNode;
import com.sconnect.rule.engine.api.ScNodeConfiguration;
import com.sconnect.rule.engine.api.ScNodeException;
import com.sconnect.rule.engine.api.util.ScNodeUtils;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.group.EntityGroup;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.msg.ScNodeConnectionType;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.dao.group.EntityGroupService;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static com.sconnect.common.util.DonAsynchron.withCallback;

public abstract class ScAbstractGroupActionNode<C extends ScAbstractGroupActionConfigration> implements ScNode {

    protected C config;

    private LoadingCache<GroupKey, Optional<EntityGroupId>> groupIdCache;

    @Override
    public void init(ScContext ctx, ScNodeConfiguration configuration) throws ScNodeException {
        this.config = loadGroupNodeActionConfig(configuration);
        CacheBuilder<Object, Object> cacheBuilder = CacheBuilder.newBuilder();
        if (this.config.getGroupCacheExpiration() > 0) {
            cacheBuilder.expireAfterWrite(this.config.getGroupCacheExpiration(), TimeUnit.SECONDS);
        }
        groupIdCache = cacheBuilder
                .build(new EntityGroupCacheLoader(ctx, createGroupIfNotExists()));
    }

    protected abstract boolean createGroupIfNotExists();

    protected abstract C loadGroupNodeActionConfig(ScNodeConfiguration configuration) throws ScNodeException;

    @Override
    public void onMsg(ScContext ctx, ScMsg msg) {
        withCallback(processEntityGroupAction(ctx, msg),
                m -> ctx.tellNext(msg, ScNodeConnectionType.SUCCESS),
                t -> ctx.tellFailure(msg, t), ctx.getDbCallbackExecutor());
    }

    private ListenableFuture<Void> processEntityGroupAction(ScContext ctx, ScMsg msg) {
        EntityId ownerId = ctx.getPeContext().getOwner(ctx.getTenantId(), msg.getOriginator());
        if (ownerId == null) {
            ownerId = ctx.getTenantId();
        }
        ListenableFuture<EntityGroupId> entityGroupIdFeature = getEntityGroup(ctx, msg, ownerId);
        return Futures.transform(entityGroupIdFeature, entityGroupId -> {
                    doProcessEntityGroupAction(ctx, msg, entityGroupId);
                    return null;
                }, ctx.getDbCallbackExecutor()
        );
    }

    protected abstract void doProcessEntityGroupAction(ScContext ctx, ScMsg msg, EntityGroupId entityGroupId);

    private ListenableFuture<EntityGroupId> getEntityGroup(ScContext ctx, ScMsg msg, EntityId ownerId) {
        String groupName = ScNodeUtils.processPattern(this.config.getGroupNamePattern(), msg);
        GroupKey key = new GroupKey(msg.getOriginator().getEntityType(), groupName, ownerId);
        return ctx.getDbCallbackExecutor().executeAsync(() -> {
            Optional<EntityGroupId> groupId = groupIdCache.get(key);
            if (groupId.isEmpty()) {
                throw new RuntimeException("No entity group found with type '" + key.getGroupType() + "' and name '" + key.getGroupName() + "'.");
            }
            return groupId.get();
        });
    }

    @Override
    public void destroy() {
        if (groupIdCache != null) {
            groupIdCache.invalidateAll();
        }
    }

    @Data
    @AllArgsConstructor
    private static class GroupKey {
        private EntityType groupType;
        private String groupName;
        private EntityId ownerId;
    }

    private static class EntityGroupCacheLoader extends CacheLoader<GroupKey, Optional<EntityGroupId>> {

        private final ScContext ctx;
        private final boolean createIfNotExists;

        private EntityGroupCacheLoader(ScContext ctx, boolean createIfNotExists) {
            this.ctx = ctx;
            this.createIfNotExists = createIfNotExists;
        }

        @Override
        public Optional<EntityGroupId> load(GroupKey key) throws Exception {
            EntityGroupService service = ctx.getPeContext().getEntityGroupService();
            Optional<EntityGroup> entityGroup =
                    service.findEntityGroupByTypeAndNameAsync(ctx.getTenantId(), key.getOwnerId(), key.getGroupType(), key.getGroupName()).get();
            if (entityGroup.isPresent()) {
                return Optional.of(entityGroup.get().getId());
            } else if (createIfNotExists) {
                EntityGroup newGroup = new EntityGroup();
                newGroup.setName(key.getGroupName());
                newGroup.setType(key.getGroupType());
                return Optional.of(service.saveEntityGroup(ctx.getTenantId(), key.getOwnerId(), newGroup).getId());
            }
            return Optional.empty();
        }
    }

}
