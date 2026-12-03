// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.context.chart;

import com.sconnect.server.common.data.report.configuration.DataKey;

@FunctionalInterface
public interface DataPostProcessFunction {

    Object apply(DataKey dataKey, long timestamp, String value);

}
