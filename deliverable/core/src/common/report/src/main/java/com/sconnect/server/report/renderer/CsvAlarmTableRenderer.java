// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer;

import org.springframework.stereotype.Component;
import com.sconnect.server.common.data.report.configuration.components.AlarmTableComponent;
import com.sconnect.server.common.data.report.configuration.components.ReportComponentType;


@Component
public class CsvAlarmTableRenderer extends AbstractCsvComponentRenderer<AlarmTableComponent> {

    @Override
    public ReportComponentType getType() {
        return ReportComponentType.ALARM_TABLE;
    }

}
