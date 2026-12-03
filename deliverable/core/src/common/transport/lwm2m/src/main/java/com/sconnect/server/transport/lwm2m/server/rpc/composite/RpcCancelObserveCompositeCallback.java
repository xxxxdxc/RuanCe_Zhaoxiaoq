// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.rpc.composite;

import org.eclipse.leshan.core.ResponseCode;
import com.sconnect.server.common.transport.TransportService;
import com.sconnect.server.gen.transport.TransportProtos;
import com.sconnect.server.transport.lwm2m.server.client.LwM2mClient;
import com.sconnect.server.transport.lwm2m.server.downlink.DownlinkRequestCallback;
import com.sconnect.server.transport.lwm2m.server.downlink.composite.ScLwM2MCancelObserveCompositeRequest;
import com.sconnect.server.transport.lwm2m.server.rpc.LwM2MRpcResponseBody;
import com.sconnect.server.transport.lwm2m.server.rpc.RpcDownlinkRequestCallbackProxy;

public class RpcCancelObserveCompositeCallback extends RpcDownlinkRequestCallbackProxy<ScLwM2MCancelObserveCompositeRequest, Integer> {

    public RpcCancelObserveCompositeCallback(TransportService transportService, LwM2mClient client, TransportProtos.ToDeviceRpcRequestMsg requestMsg, DownlinkRequestCallback<ScLwM2MCancelObserveCompositeRequest, Integer> callback) {
        super(transportService, client, requestMsg, callback);
    }

    @Override
    protected void sendRpcReplyOnSuccess(Integer response) {
        reply(LwM2MRpcResponseBody.builder().result(ResponseCode.CONTENT.getName()).value(response.toString()).build());
    }
}
