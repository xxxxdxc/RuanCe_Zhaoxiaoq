// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.report.configuration;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import com.sconnect.server.common.data.report.ScReportFormat;
import com.sconnect.server.common.data.report.configuration.style.Insets;
import com.sconnect.server.common.data.report.configuration.style.PageOrientation;
import com.sconnect.server.common.data.report.configuration.style.PageSize;

@Data
@SuperBuilder
@NoArgsConstructor
public class PdfReportTemplateConfig extends AbstractReportTemplateConfig {

    private PageSize pageSize;
    private PageOrientation pageOrientation;
    private Insets pageMargins;
    private String pageBackground;
    private HeaderFooter header;
    private HeaderFooter footer;

    @Override
    public ScReportFormat getFormat() {
        return ScReportFormat.PDF;
    }

}
