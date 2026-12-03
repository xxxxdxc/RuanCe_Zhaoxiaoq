// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.user;

import com.google.protobuf.InvalidProtocolBufferException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.SerializationException;
import org.springframework.stereotype.Service;
import com.sconnect.server.cache.CacheSpecsMap;
import com.sconnect.server.cache.RedisScTransactionalCache;
import com.sconnect.server.cache.TBRedisCacheConfiguration;
import com.sconnect.server.cache.ScRedisSerializer;
import com.sconnect.server.common.data.CacheConstants;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.permission.MergedGroupPermissionInfo;
import com.sconnect.server.common.data.permission.MergedUserPermissions;
import com.sconnect.server.common.data.permission.Operation;
import com.sconnect.server.common.data.permission.Resource;
import com.sconnect.server.gen.transport.TransportProtos;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@ConditionalOnProperty(prefix = "cache", value = "type", havingValue = "redis")
@Service("PermissionCache")
public class UserPermissionRedisCache extends RedisScTransactionalCache<UserPermissionCacheKey, MergedUserPermissions> {

    public UserPermissionRedisCache(CacheSpecsMap cacheSpecsMap, RedisConnectionFactory connectionFactory, TBRedisCacheConfiguration configuration) {
        super(CacheConstants.USER_PERMISSIONS_CACHE, cacheSpecsMap, connectionFactory, configuration, new ScRedisSerializer<>() {
            @Override
            public byte[] serialize(MergedUserPermissions result) throws SerializationException {
                TransportProtos.MergedUserPermissionsProto.Builder builder = TransportProtos.MergedUserPermissionsProto.newBuilder();
                result.getGenericPermissions().forEach(((resource, operations) ->
                        builder.addGeneric(TransportProtos.GenericUserPermissionsProto.newBuilder()
                                .setResource(resource.name())
                                .addAllOperation(operations.stream().map(Operation::name).collect(Collectors.toList())))));
                result.getGroupPermissions().forEach((entityGroupId, mergedGroupPermissionInfo) ->
                        builder.addGroup(TransportProtos.GroupUserPermissionsProto.newBuilder()
                                .setEntityGroupIdMSB(entityGroupId.getId().getMostSignificantBits())
                                .setEntityGroupIdLSB(entityGroupId.getId().getLeastSignificantBits())
                                .setEntityType(mergedGroupPermissionInfo.getEntityType().name())
                                .addAllOperation(mergedGroupPermissionInfo.getOperations().stream().map(Operation::name).collect(Collectors.toList()))
                        ));

                return builder.build().toByteArray();
            }

            @Override
            public MergedUserPermissions deserialize(UserPermissionCacheKey key, byte[] bytes) throws SerializationException {
                TransportProtos.MergedUserPermissionsProto proto;
                try {
                    proto = TransportProtos.MergedUserPermissionsProto.parseFrom(bytes);
                } catch (InvalidProtocolBufferException e) {
                    throw new RuntimeException("Failed to deserialize merged user permission cache entry");
                }
                Map<Resource, Set<Operation>> genericPermissions = new HashMap<>();
                Map<EntityGroupId, MergedGroupPermissionInfo> groupSpecificPermissions = new HashMap<>();

                for (TransportProtos.GenericUserPermissionsProto genericPermissionsProto : proto.getGenericList()) {
                    HashSet<Operation> operations = new HashSet<>();
                    genericPermissionsProto.getOperationList().forEach(o -> operations.add(Operation.valueOf(o)));
                    genericPermissions.put(Resource.valueOf(genericPermissionsProto.getResource()), operations);
                }
                for (TransportProtos.GroupUserPermissionsProto groupPermissionsProto : proto.getGroupList()) {
                    HashSet<Operation> operations = new HashSet<>();
                    groupPermissionsProto.getOperationList().forEach(o -> operations.add(Operation.valueOf(o)));
                    groupSpecificPermissions.put(new EntityGroupId(new UUID(groupPermissionsProto.getEntityGroupIdMSB(), groupPermissionsProto.getEntityGroupIdLSB())),
                            new MergedGroupPermissionInfo(EntityType.valueOf(groupPermissionsProto.getEntityType()), operations));
                }
                return new MergedUserPermissions(genericPermissions, groupSpecificPermissions);
            }
        });
    }

}
