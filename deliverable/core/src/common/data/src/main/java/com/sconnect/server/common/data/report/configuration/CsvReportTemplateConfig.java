// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.report.configuration;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.sconnect.server.common.data.report.ScReportFormat;

@Data
@NoArgsConstructor
@SuperBuilder
public class CsvReportTemplateConfig extends AbstractReportTemplateConfig {

    @Override
    public ScReportFormat getFormat() {
        return ScReportFormat.CSV;
    }

}
