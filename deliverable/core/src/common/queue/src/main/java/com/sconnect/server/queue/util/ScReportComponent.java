// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.queue.util;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Retention(RetentionPolicy.RUNTIME)
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.REPORT + "' || ('${queue.report.mode:local}' == 'local' && " +
                         "('${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' || '${service.type:null}'=='" + ScServiceTypes.CORE + "'))")
public @interface ScReportComponent {
}
