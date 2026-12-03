// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.session.manager;

import io.grpc.stub.StreamObserver;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.edge.EdgeEvent;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.gen.edge.v1.RequestMsg;
import com.sconnect.server.gen.edge.v1.ResponseMsg;
import com.sconnect.server.service.edge.rpc.EdgeSessionState;

import java.util.UUID;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.BiConsumer;

public interface EdgeGrpcSessionManager {

    StreamObserver<RequestMsg> initInputStream(StreamObserver<ResponseMsg> outputStream,
                                               BiConsumer<EdgeId, EdgeGrpcSessionManager> sessionOpenListener,
                                               BiConsumer<Edge, UUID> sessionCloseListener,
                                               ScheduledExecutorService sendDownlinkExecutorService);
    EdgeSessionState getState();
    void addEventToHighPriorityQueue(EdgeEvent edgeEvent);
    void startSyncProcess(boolean fullSync);
    void onEdgeConnect();
    void onEdgeEventUpdate();
    void onConfigurationUpdate(Edge edge);
    void onEdgeDisconnect();
    void onEdgeRemoval();
    void destroyAndMarkAsZombieIfFailed();
    boolean destroy();

}
