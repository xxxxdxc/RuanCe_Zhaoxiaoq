// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.DataConstants;
import com.sconnect.server.common.data.id.QueueId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.queue.Queue;
import com.sconnect.server.gen.edge.v1.QueueUpdateMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;
import com.sconnect.server.service.entitiy.queue.ScQueueService;

import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Component
@ScCoreComponent
public class QueueCloudProcessor extends BaseEdgeProcessor {

    @Autowired
    private ScQueueService scQueueService;

    private final Lock queueCreationLock = new ReentrantLock();

    public ListenableFuture<Void> processQueueMsgFromCloud(TenantId tenantId, QueueUpdateMsg queueUpdateMsg) {
        QueueId queueId = new QueueId(new UUID(queueUpdateMsg.getIdMSB(), queueUpdateMsg.getIdLSB()));
        try {
            cloudSynchronizationManager.getSync().set(true);
            switch (queueUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE:
                case ENTITY_UPDATED_RPC_MESSAGE:
                    queueCreationLock.lock();
                    try {
                        Queue queue = JacksonUtil.fromString(queueUpdateMsg.getEntity(), Queue.class);
                        if (queue == null) {
                            throw new RuntimeException("[{" + tenantId + "}] queueUpdateMsg {" + queueUpdateMsg + "} cannot be converted to queue");
                        }

                        deleteMainQueueIfIdMismatches(queue);

                        Queue queueById = edgeCtx.getQueueService().findQueueById(tenantId, queueId);
                        boolean create = queueById == null;
                        edgeCtx.getQueueService().saveQueue(queue);
                        scQueueService.saveQueue(queue);
                    } finally {
                        queueCreationLock.unlock();
                    }
                    break;
                case ENTITY_DELETED_RPC_MESSAGE:
                    Queue queue = edgeCtx.getQueueService().findQueueById(tenantId, queueId);
                    if (queue != null) {
                        scQueueService.deleteQueue(tenantId, queueId);
                    }
                    break;
                case UNRECOGNIZED:
                    return handleUnsupportedMsgType(queueUpdateMsg.getMsgType());
            }
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
        return Futures.immediateFuture(null);
    }

    private void deleteMainQueueIfIdMismatches(Queue cloudQueue) {
        if (DataConstants.MAIN_QUEUE_NAME.equals(cloudQueue.getName())) {
            Queue mainEdgeQueue = edgeCtx.getQueueService().findQueueByTenantIdAndName(TenantId.SYS_TENANT_ID, DataConstants.MAIN_QUEUE_NAME);
            if (mainEdgeQueue != null && !mainEdgeQueue.getId().equals(cloudQueue.getId())) {
                scQueueService.deleteQueue(mainEdgeQueue.getTenantId(), mainEdgeQueue.getId());
            }
        }
    }

}
