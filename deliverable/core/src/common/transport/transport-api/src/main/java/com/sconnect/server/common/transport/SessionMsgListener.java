// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.transport;

import com.sconnect.server.common.data.Device;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.data.id.DeviceId;
import com.sconnect.server.gen.transport.TransportProtos.AttributeUpdateNotificationMsg;
import com.sconnect.server.gen.transport.TransportProtos.GetAttributeResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.ResourceDeleteMsg;
import com.sconnect.server.gen.transport.TransportProtos.ResourceUpdateMsg;
import com.sconnect.server.gen.transport.TransportProtos.SessionCloseNotificationProto;
import com.sconnect.server.gen.transport.TransportProtos.SessionInfoProto;
import com.sconnect.server.gen.transport.TransportProtos.ToDeviceRpcRequestMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToServerRpcResponseMsg;
import com.sconnect.server.gen.transport.TransportProtos.ToTransportUpdateCredentialsProto;
import com.sconnect.server.gen.transport.TransportProtos.UplinkNotificationMsg;

import java.util.Optional;
import java.util.UUID;

public interface SessionMsgListener {

    void onGetAttributesResponse(GetAttributeResponseMsg getAttributesResponse);

    void onAttributeUpdate(UUID sessionId, AttributeUpdateNotificationMsg attributeUpdateNotification);

    void onRemoteSessionCloseCommand(UUID sessionId, SessionCloseNotificationProto sessionCloseNotification);

    void onToDeviceRpcRequest(UUID sessionId, ToDeviceRpcRequestMsg toDeviceRequest);

    void onToServerRpcResponse(ToServerRpcResponseMsg toServerResponse);

    default void onUplinkNotification(UplinkNotificationMsg notificationMsg){};

    default void onToTransportUpdateCredentials(ToTransportUpdateCredentialsProto toTransportUpdateCredentials){}

    default void onDeviceProfileUpdate(SessionInfoProto newSessionInfo, DeviceProfile deviceProfile) {}

    default void onDeviceUpdate(SessionInfoProto sessionInfo, Device device,
                                Optional<DeviceProfile> deviceProfileOpt) {}

    default void onDeviceDeleted(DeviceId deviceId) {}

    default void onResourceUpdate(ResourceUpdateMsg resourceUpdateMsgOpt) {}

    default void onResourceDelete(ResourceDeleteMsg resourceUpdateMsgOpt) {}
}
