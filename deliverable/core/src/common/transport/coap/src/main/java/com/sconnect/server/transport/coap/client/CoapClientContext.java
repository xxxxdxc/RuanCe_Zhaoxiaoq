// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.coap.client;

import org.eclipse.californium.core.observe.ObserveRelation;
import org.eclipse.californium.core.server.resources.CoapExchange;
import com.sconnect.server.common.adaptor.AdaptorException;
import com.sconnect.server.common.data.DeviceProfile;
import com.sconnect.server.common.transport.auth.ValidateDeviceCredentialsResponse;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.transport.coap.CoapSessionMsgType;

import java.util.concurrent.atomic.AtomicInteger;

public interface CoapClientContext {

    boolean registerAttributeObservation(ScCoapClientState clientState, String token, CoapExchange exchange);

    boolean registerRpcObservation(ScCoapClientState clientState, String token, CoapExchange exchange);

    AtomicInteger getNotificationCounterByToken(String token);

    ScCoapClientState getOrCreateClient(CoapSessionMsgType type, ValidateDeviceCredentialsResponse deviceCredentials, DeviceProfile deviceProfile) throws AdaptorException;

    TransportProtos.SessionInfoProto getNewSyncSession(ScCoapClientState clientState);

    void deregisterAttributeObservation(ScCoapClientState clientState, String token, CoapExchange exchange);

    void deregisterRpcObservation(ScCoapClientState clientState, String token, CoapExchange exchange);

    void reportActivity();

    void registerObserveRelation(String token, ObserveRelation relation);

    void deregisterObserveRelation(String token);

    boolean awake(ScCoapClientState client);
}
