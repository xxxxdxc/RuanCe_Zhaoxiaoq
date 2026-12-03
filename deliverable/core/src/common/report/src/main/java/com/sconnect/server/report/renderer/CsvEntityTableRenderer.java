// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.report.configuration.components.EntityTableComponent;
import com.sconnect.server.common.data.report.configuration.components.ReportComponentType;


@Component
public class CsvEntityTableRenderer extends AbstractCsvComponentRenderer<EntityTableComponent> {

    @Override
    public ReportComponentType getType() {
        return ReportComponentType.ENTITY_TABLE;
    }

}
