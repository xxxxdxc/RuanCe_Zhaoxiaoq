// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.transport;

import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.DeviceTransportType;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.plugin.ComponentLifecycleEvent;
import com.sconnect.server.common.data.rpc.RpcStatus;
import com.sconnect.server.common.msg.ScMsgMetaData;
import com.sconnect.server.common.transport.auth.GetOrCreateDeviceFromGatewayResponse;
import com.sconnect.server.common.transport.auth.ValidateDeviceCredentialsResponse;
import com.sconnect.server.common.transport.service.SessionMetaData;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.gen.transport.TransportProtos.ClaimDeviceMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetAttributeRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetDeviceCredentialsRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetDeviceCredentialsResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetDeviceRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetDeviceResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetEntityProfileRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetEntityProfileResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetOrCreateDeviceFromGatewayRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetOtaPackageRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetOtaPackageResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetResourceRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetResourceResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetSnmpDevicesRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetSnmpDevicesResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.LwM2MRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.LwM2MResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.PostAttributeMsg;
import com.sconnect.server.gen.transport.TransportProtos.PostTelemetryMsg;
import com.sconnect.server.gen.transport.TransportProtos.ProvisionDeviceRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.ProvisionDeviceResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.SessionEventMsg;
import com.sconnect.server.gen.transport.TransportProtos.SessionInfoProto;
import com.sconnect.server.gen.transport.TransportProtos.SubscribeToAttributeUpdatesMsg;
import com.sconnect.server.gen.transport.TransportProtos.SubscribeToRPCMsg;
import com.sconnect.server.gen.transport.TransportProtos.SubscriptionInfoProto;
import com.sconnect.server.gen.transport.TransportProtos.ToDeviceRpcRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToDeviceRpcResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToServerRpcRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.TransportToDeviceActorMsg;
import com.sconnect.server.gen.transport.TransportProtos.ValidateBasicMqttCredRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.ValidateDeviceLwM2MCredentialsRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.ValidateDeviceTokenRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.ValidateDeviceX509CertRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.ValidateOrCreateDeviceX509CertRequestMsg;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicInteger;

public interface TransportService {

    GetEntityProfileResponseMsg getEntityProfile(GetEntityProfileRequestMsg msg);

    List<TransportProtos.GetQueueRoutingInfoResponseMsg> getQueueRoutingInfo(TransportProtos.GetAllQueueRoutingInfoRequestMsg msg);

    GetResourceResponseMsg getResource(GetResourceRequestMsg msg);

    GetSnmpDevicesResponseMsg getSnmpDevicesIds(GetSnmpDevicesRequestMsg requestMsg);

    GetDeviceResponseMsg getDevice(GetDeviceRequestMsg requestMsg);

    GetDeviceCredentialsResponseMsg getDeviceCredentials(GetDeviceCredentialsRequestMsg requestMsg);

    void process(DeviceTransportType transportType, ValidateDeviceTokenRequestMsg msg,
                 TransportServiceCallback<ValidateDeviceCredentialsResponse> callback);

    void process(DeviceTransportType transportType, ValidateBasicMqttCredRequestMsg msg,
                 TransportServiceCallback<ValidateDeviceCredentialsResponse> callback);

    void process(DeviceTransportType transportType, ValidateDeviceX509CertRequestMsg msg,
                 TransportServiceCallback<ValidateDeviceCredentialsResponse> callback);

    void process(DeviceTransportType transportType, ValidateOrCreateDeviceX509CertRequestMsg msg,
                 TransportServiceCallback<ValidateDeviceCredentialsResponse> callback);

    void process(ValidateDeviceLwM2MCredentialsRequestMsg msg,
                 TransportServiceCallback<ValidateDeviceCredentialsResponse> callback);

    void process(TenantId tenantId, GetOrCreateDeviceFromGatewayRequestMsg msg,
                 TransportServiceCallback<GetOrCreateDeviceFromGatewayResponse> callback);

    void process(ProvisionDeviceRequestMsg msg,
                 TransportServiceCallback<ProvisionDeviceResponseMsg> callback);

    void onProfileUpdate(DeviceProfile deviceProfile);

    void process(LwM2MRequestMsg msg,
                 TransportServiceCallback<LwM2MResponseMsg> callback);

    void process(SessionInfoProto sessionInfo, SessionEventMsg msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, PostTelemetryMsg msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, PostTelemetryMsg msg, ScMsgMetaData md, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, PostAttributeMsg msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, PostAttributeMsg msg, ScMsgMetaData md, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, GetAttributeRequestMsg msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, SubscribeToAttributeUpdatesMsg msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, SubscribeToRPCMsg msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, ToDeviceRpcResponseMsg msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, ToServerRpcRequestMsg msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, ToDeviceRpcRequestMsg msg, RpcStatus rpcStatus, boolean reportActivity, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, ToDeviceRpcRequestMsg msg, RpcStatus rpcStatus, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, SubscriptionInfoProto msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfo, ClaimDeviceMsg msg, TransportServiceCallback<Void> callback);

    void process(TransportToDeviceActorMsg msg, TransportServiceCallback<Void> callback);

    void process(SessionInfoProto sessionInfoProto, GetOtaPackageRequestMsg msg, TransportServiceCallback<GetOtaPackageResponseMsg> callback);

    SessionMetaData registerAsyncSession(SessionInfoProto sessionInfo, SessionMsgListener listener);

    SessionMetaData registerSyncSession(SessionInfoProto sessionInfo, SessionMsgListener listener, long timeout);

    void recordActivity(SessionInfoProto sessionInfo);

    void lifecycleEvent(TenantId tenantId, DeviceId deviceId, ComponentLifecycleEvent eventType, boolean success, Throwable error);

    void errorEvent(TenantId tenantId, DeviceId deviceId, String method, Throwable error);

    void deregisterSession(SessionInfoProto sessionInfo);

    void log(SessionInfoProto sessionInfo, String msg);

    void notifyAboutUplink(SessionInfoProto sessionInfo, TransportProtos.UplinkNotificationMsg build, TransportServiceCallback<Void> empty);

    ExecutorService getCallbackExecutor();

    boolean hasSession(SessionInfoProto sessionInfo);

    void createGaugeStats(String statsName, AtomicInteger number, String... tags);

}
