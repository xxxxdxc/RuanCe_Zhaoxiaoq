// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud;

import com.google.common.util.concurrent.FutureCallback;
import lombok.extern.slf4j.Slf4j;
import com.sconnect.edge.rpc.EdgeRpcClient;
import com.sconnect.server.common.data.EdgeUtils;
import com.sconnect.server.gen.edge.v1.DownlinkMsg;
import com.sconnect.server.gen.edge.v1.DownlinkResponseMsg;
import com.sconnect.server.service.cloud.info.EdgeInfoHolder;

import java.util.List;

@Slf4j
public class DownlinkMsgProcessedCallback implements FutureCallback<List<Void>> {

    private final EdgeRpcClient client;
    private final EdgeInfoHolder edgeInfo;
    private final DownlinkMsg downlinkMsg;

    public DownlinkMsgProcessedCallback(EdgeRpcClient client, EdgeInfoHolder edgeInfo, DownlinkMsg downlinkMsg) {
        this.client = client;
        this.edgeInfo = edgeInfo;
        this.downlinkMsg = downlinkMsg;
    }

    @Override
    public void onSuccess(List<Void> result) {
        log.trace("[{}] DownlinkMsg has been processed successfully! DownlinkMsgId {}", edgeInfo.getRoutingKey(), downlinkMsg.getDownlinkMsgId());
        DownlinkResponseMsg downlinkResponseMsg = DownlinkResponseMsg.newBuilder()
                .setDownlinkMsgId(downlinkMsg.getDownlinkMsgId())
                .setSuccess(true).build();

        client.sendDownlinkResponseMsg(downlinkResponseMsg);
    }

    @Override
    public void onFailure(Throwable t) {
        log.error("[{}] Failed to process DownlinkMsg! DownlinkMsgId {}", edgeInfo.getRoutingKey(), downlinkMsg.getDownlinkMsgId());
        String errorMsg = EdgeUtils.createErrorMsgFromRootCauseAndStackTrace(t);
        DownlinkResponseMsg downlinkResponseMsg = DownlinkResponseMsg.newBuilder()
                .setDownlinkMsgId(downlinkMsg.getDownlinkMsgId())
                .setSuccess(false).setErrorMsg(errorMsg).build();

        client.sendDownlinkResponseMsg(downlinkResponseMsg);
    }
}
