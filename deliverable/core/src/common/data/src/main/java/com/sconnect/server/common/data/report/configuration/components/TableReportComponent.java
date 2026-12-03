// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.common.data.report.configuration.components;

import com.sconnect.server.common.data.report.configuration.TableSortOrder;
import com.sconnect.server.common.data.report.configuration.style.Heading;

public interface TableReportComponent extends DataReportComponent {

    boolean isShowTableHeading();

    Heading getTableHeading();

    TableSortOrder getTableSortOrder();

}
