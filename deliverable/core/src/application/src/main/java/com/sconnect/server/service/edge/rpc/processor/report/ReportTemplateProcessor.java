// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.service.edge.rpc.processor.report;

import com.google.common.util.concurrent.ListenableFuture;
import com.sconnect.server.common.data.edge.Edge;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.gen.edge.v1.ReportTemplateUpdateMsg;
import com.sconnect.server.service.edge.rpc.processor.EdgeProcessor;

public interface ReportTemplateProcessor extends EdgeProcessor {

    ListenableFuture<Void> processReportTemplateMsgFromEdge(TenantId tenantId, Edge edge, ReportTemplateUpdateMsg reportTemplateUpdateMsg);

}
