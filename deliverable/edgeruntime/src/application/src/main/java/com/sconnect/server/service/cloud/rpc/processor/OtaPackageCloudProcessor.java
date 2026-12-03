// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cloud.rpc.processor;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import com.sconnect.common.util.JacksonUtil;
import com.sconnect.server.common.data.OtaPackage;
import com.sconnect.server.common.data.OtaPackageInfo;
import com.sconnect.server.common.data.id.OtaPackageId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.OtaPackageUpdateMsg;
import com.sconnect.server.queue.util.ScCoreComponent;
import com.sconnect.server.service.edge.rpc.processor.BaseEdgeProcessor;

import java.util.UUID;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Slf4j
@Component
@ScCoreComponent
public class OtaPackageCloudProcessor extends BaseEdgeProcessor {

    private final Lock otaPackageCreationLock = new ReentrantLock();

    public ListenableFuture<Void> processOtaPackageMsgFromCloud(TenantId tenantId, OtaPackageUpdateMsg otaPackageUpdateMsg) {
        OtaPackageId otaPackageId = new OtaPackageId(new UUID(otaPackageUpdateMsg.getIdMSB(), otaPackageUpdateMsg.getIdLSB()));
        try {
            cloudSynchronizationManager.getSync().set(true);
            switch (otaPackageUpdateMsg.getMsgType()) {
                case ENTITY_CREATED_RPC_MESSAGE:
                case ENTITY_UPDATED_RPC_MESSAGE:
                    otaPackageCreationLock.lock();
                    try {
                        OtaPackage otaPackage = JacksonUtil.fromString(otaPackageUpdateMsg.getEntity(), OtaPackage.class);
                        if (otaPackage == null) {
                            throw new RuntimeException("[{" + tenantId + "}] otaPackageUpdateMsg {" + otaPackageUpdateMsg + "} cannot be converted to ota package");
                        }
                        if (otaPackage.getData() == null) {
                            edgeCtx.getOtaPackageService().saveOtaPackageInfo(new OtaPackageInfo(otaPackage), otaPackage.hasUrl());
                        } else {
                            edgeCtx.getOtaPackageService().saveOtaPackage(otaPackage);
                        }
                    } finally {
                        otaPackageCreationLock.unlock();
                    }
                    break;
                case ENTITY_DELETED_RPC_MESSAGE:
                    OtaPackage otaPackage = edgeCtx.getOtaPackageService().findOtaPackageById(tenantId, otaPackageId);
                    if (otaPackage != null) {
                        edgeCtx.getOtaPackageService().deleteOtaPackage(tenantId, otaPackageId);
                    }
                    break;
                case UNRECOGNIZED:
                    return handleUnsupportedMsgType(otaPackageUpdateMsg.getMsgType());
            }
        } finally {
            cloudSynchronizationManager.getSync().remove();
        }
        return Futures.immediateFuture(null);
    }

}
