// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.cluster;

import com.sconnect.integration.api.data.IntegrationDownlinkMsg;
import com.sconnect.server.common.data.ApiUsageState;
import com.sconnect.server.common.data.Customer;
import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.ScResourceInfo;
import com.sconnect.server.common.data.Tenant;
import com.sconnect.server.common.data.TenantProfile;
import com.sconnect.server.common.data.User;
import com.sconnect.server.common.data.agent.AgentAppEvent;
import com.sconnect.server.common.data.agent.AgentAppUnitInfo;
import com.sconnect.server.common.data.agent.AgentBulkAction;
import com.sconnect.server.common.data.agent.BulkOperationRequest;
import com.sconnect.server.common.data.asset.Asset;
import com.sconnect.server.common.data.cf.CalculatedField;
import com.sconnect.server.common.data.edge.EdgeEventActionType;
import com.sconnect.server.common.data.edge.EdgeEventType;
import com.sconnect.server.common.data.id.AgentId;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.EntityGroupId;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.data.relation.EntityRelation;
import com.sconnect.server.common.msg.ScMsg;
import com.sconnect.server.common.msg.ToDeviceActorNotificationMsg;
import com.sconnect.server.common.msg.edge.EdgeEventUpdateMsg;
import com.sconnect.server.common.msg.edge.EdgeHighPriorityMsg;
import com.sconnect.server.common.msg.edge.FromEdgeSyncResponse;
import com.sconnect.server.common.msg.edge.ToEdgeSyncRequest;
import com.sconnect.server.common.msg.plugin.ComponentLifecycleMsg;
import com.sconnect.server.common.msg.queue.TopicPartitionInfo;
import com.sconnect.server.common.msg.rpc.FromDeviceRpcResponse;
import com.sconnect.server.gen.transport.TransportProtos.RestApiCallResponseMsgProto;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCalculatedFieldNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToCoreNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToEdgeMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToRuleEngineNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToVersionControlServiceMsg;
import com.sconnect.server.queue.ScQueueCallback;
import com.sconnect.server.queue.ScQueueClusterService;

import java.util.UUID;

public interface ScClusterService extends ScQueueClusterService {

    void pushMsgToCore(TopicPartitionInfo tpi, UUID msgKey, ToCoreMsg msg, ScQueueCallback callback);

    void pushMsgToCore(TenantId tenantId, EntityId entityId, ToCoreMsg msg, ScQueueCallback callback);

    void pushMsgToCore(ToDeviceActorNotificationMsg msg, ScQueueCallback callback);

    void broadcastToCore(ToCoreNotificationMsg msg);

    void broadcastToRuleEngine(ToRuleEngineNotificationMsg msg);

    void broadcastToCalculatedFields(ToCalculatedFieldNotificationMsg build, ScQueueCallback callback);

    void pushMsgToVersionControl(TenantId tenantId, ToVersionControlServiceMsg msg, ScQueueCallback callback);

    void pushNotificationToCore(String targetServiceId, IntegrationDownlinkMsg downlink, ScQueueCallback callback);

    void pushNotificationToCore(String targetServiceId, FromDeviceRpcResponse response, ScQueueCallback callback);

    void pushNotificationToCore(String targetServiceId, RestApiCallResponseMsgProto msg, ScQueueCallback callback);

    void pushMsgToRuleEngine(TopicPartitionInfo tpi, UUID msgId, ToRuleEngineMsg msg, ScQueueCallback callback);

    void pushMsgToRuleEngine(TenantId tenantId, EntityId entityId, ScMsg msg, ScQueueCallback callback);

    void pushMsgToRuleEngine(TenantId tenantId, EntityId entityId, ScMsg msg, boolean useQueueFromScMsg, ScQueueCallback callback);

    void pushNotificationToRuleEngine(String targetServiceId, FromDeviceRpcResponse response, ScQueueCallback callback);

    void pushNotificationToTransport(String targetServiceId, ToTransportMsg response, ScQueueCallback callback);

    void pushMsgToCalculatedFields(TenantId tenantId, EntityId entityId, ToCalculatedFieldMsg msg, ScQueueCallback callback);

    void pushMsgToCalculatedFields(TopicPartitionInfo tpi, UUID msgId, ToCalculatedFieldMsg msg, ScQueueCallback callback);

    void broadcastEntityStateChangeEvent(TenantId tenantId, EntityId entityId, ComponentLifecycleEvent state);

    void broadcast(ComponentLifecycleMsg componentLifecycleMsg);

    void onDeviceProfileChange(DeviceProfile deviceProfile, DeviceProfile oldDeviceProfile, ScQueueCallback callback);

    void onDeviceProfileDelete(DeviceProfile deviceProfile, ScQueueCallback callback);

    void onTenantProfileChange(TenantProfile tenantProfile, ScQueueCallback callback);

    void onTenantProfileDelete(TenantProfile tenantProfile, ScQueueCallback callback);

    void onTenantChange(Tenant tenant, ScQueueCallback callback);

    void onTenantDelete(Tenant tenant, ScQueueCallback callback);

    void onApiStateChange(ApiUsageState apiUsageState, ScQueueCallback callback);

    void onDeviceUpdated(Device device, Device old);

    void onDeviceDeleted(TenantId tenantId, Device device, ScQueueCallback callback);

    void onDeviceAssignedToTenant(TenantId oldTenantId, Device device);

    void onAssetUpdated(Asset asset, Asset old);

    void onAssetDeleted(TenantId tenantId, Asset asset, ScQueueCallback callback);

    void onResourceChange(ScResourceInfo resource, ScQueueCallback callback);

    void onResourceDeleted(ScResourceInfo resource, ScQueueCallback callback);

    void onEdgeHighPriorityMsg(EdgeHighPriorityMsg msg);

    void onEdgeEventUpdate(EdgeEventUpdateMsg msg);

    void onEdgeStateChangeEvent(ComponentLifecycleMsg msg);

    void pushEdgeSyncRequestToEdge(ToEdgeSyncRequest request);

    void pushEdgeSyncResponseToCore(FromEdgeSyncResponse response, String requestServiceId);

    void pushMsgToEdge(TenantId tenantId, EntityId entityId, ToEdgeMsg msg, ScQueueCallback callback);

    void sendNotificationMsgToEdge(TenantId tenantId, EdgeId edgeId, EntityId entityId, String body, EdgeEventType type,
                                   EdgeEventActionType action, EdgeId sourceEdgeId);

    void sendNotificationMsgToEdge(TenantId tenantId, EdgeId edgeId, EntityId entityId, String body, EdgeEventType type,
                                   EdgeEventActionType action, EntityType entityGroupType, EntityGroupId entityGroupId, EdgeId sourceEdgeId);

    void onUserUpdated(User user, User oldUser);

    void onCustomerUpdated(Customer customer, Customer oldCustomer);

    void onCalculatedFieldUpdated(CalculatedField calculatedField, CalculatedField oldCalculatedField, ScQueueCallback callback);

    void onCalculatedFieldDeleted(CalculatedField calculatedField, ScQueueCallback callback);

    void onRelationUpdated(TenantId tenantId, EntityRelation entityRelation, ScQueueCallback callback);

    void onRelationDeleted(TenantId tenantId, EntityRelation entityRelation, ScQueueCallback callback);

    void onAgentAppEvent(TenantId tenantId, AgentId agentId, AgentAppEvent event);

    void onAgentAppEventCancelled(TenantId tenantId, AgentId agentId, AgentAppEvent event);

    void startAgentLogStream(TenantId tenantId, AgentAppUnitInfo info);

    void stopAgentLogStream(TenantId tenantId, AgentAppUnitInfo info);

    void pushMsgToAgentBulkOps(AgentBulkAction bulkAction, BulkOperationRequest request);
}
