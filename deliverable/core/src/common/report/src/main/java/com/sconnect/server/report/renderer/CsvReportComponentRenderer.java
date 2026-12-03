// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer;

import com.sconnect.server.common.data.report.configuration.components.ReportComponentType;
import com.sconnect.server.common.data.report.configuration.components.TableReportComponent;
import com.sconnect.server.report.context.ComponentData;

import java.util.List;

public interface CsvReportComponentRenderer<C extends TableReportComponent> {

    List<List<String>> render(C component, ComponentData componentData);

    ReportComponentType getType();

}
