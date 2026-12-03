// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.cloud;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.cloud.CloudEvent;
import com.sconnect.server.common.data.page.PageData;
import com.sconnect.server.common.data.page.TimePageLink;
import com.sconnect.server.dao.Dao;

import java.util.UUID;

public interface TsKvCloudEventDao extends Dao<CloudEvent> {

    ListenableFuture<Void> saveAsync(CloudEvent cloudEvent);

    PageData<CloudEvent> findCloudEvents(UUID tenantId, Long seqIdStart, Long seqIdEnd, TimePageLink pageLink);

    void cleanupEvents(long eventsTtl);

}
