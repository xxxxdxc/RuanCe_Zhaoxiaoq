// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.edgequery.fields;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.sconnect.server.common.data.report.ScReportFormat;

import java.util.UUID;

@Data
@NoArgsConstructor
@SuperBuilder
public class ReportFields extends AbstractEntityFields {

    private String format;

    public ReportFields(UUID id, long createdTime, UUID tenantId, UUID customerId, String name, ScReportFormat format) {
        super(id, createdTime, tenantId, customerId, name, null);
        this.format = format.name();
    }
}
