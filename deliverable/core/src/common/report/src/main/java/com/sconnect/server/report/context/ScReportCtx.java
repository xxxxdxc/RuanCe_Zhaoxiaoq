// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.context;

import com.google.common.util.concurrent.ListenableFuture;
import lombok.Data;
import lombok.experimental.SuperBuilder;
import com.sconnect.script.api.scexpression.ScExpressionInvokeService;
import com.sconnect.server.common.data.id.EntityId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.report.configuration.ReportTemplateConfig;

import java.io.Closeable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Data
@SuperBuilder(toBuilder = true)
public abstract class ScReportCtx implements Closeable {

    private final TenantId tenantId;
    private final ReportTemplateConfig configuration;
    private final String timeZone;
    private final UserId userId;
    private final EntityId userOwnerId;
    private final String accessToken;
    private final long accessTokenExpTs;
    private final String reportCreatedTime;
    private final boolean nonProduction;

    private final Map<String, Object> params = new HashMap<>();
    private final Map<String, UUID> scripts = new HashMap<>();
    private final ScExpressionInvokeService scExpressionInvokeService;

    public abstract ScReportCtx createSubReportCxt(ReportTemplateConfig reportTemplateConfig);

    @Override
    public void close() throws IOException {
        getScripts().values().forEach(scriptId -> {
            if (scriptId != null) {
                scExpressionInvokeService.release(scriptId);
            }
        });
    }

}
