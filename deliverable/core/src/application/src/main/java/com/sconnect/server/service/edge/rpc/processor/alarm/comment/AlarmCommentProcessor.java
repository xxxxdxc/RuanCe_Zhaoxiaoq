// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.edge.rpc.processor.alarm.comment;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.AlarmCommentUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.EdgeProcessor;

public interface AlarmCommentProcessor extends EdgeProcessor {

    ListenableFuture<Void> processAlarmCommentMsgFromEdge(TenantId tenantId, EdgeId edgeId, AlarmCommentUpdateMsg alarmCommentUpdateMsg);

}
