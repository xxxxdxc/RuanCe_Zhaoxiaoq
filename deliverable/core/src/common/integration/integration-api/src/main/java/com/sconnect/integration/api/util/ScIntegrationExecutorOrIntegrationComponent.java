// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.util;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;

import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Inherited
@Retention(RetentionPolicy.RUNTIME)
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' || '${service.type:null}'=='" + ScServiceTypes.INTEGRATION_EXECUTOR + "' || '${service.type:null}'=='" + ScServiceTypes.INTEGRATION + "'")
public @interface ScIntegrationExecutorOrIntegrationComponent {}
