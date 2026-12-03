// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.coapserver;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;

import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Inherited
@Retention(RetentionPolicy.RUNTIME)
@ConditionalOnExpression("('${service.type:null}'=='" + ScServiceTypes.CORE + "' || '${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' || '${service.type:null}'=='" + ScServiceTypes.INTEGRATION_EXECUTOR + "') " +
        "&& '${coap.server.enabled:false}'=='true' || '${service.type:null}'=='" + ScServiceTypes.TRANSPORT + "' || '${service.type:null}'=='" + ScServiceTypes.INTEGRATION + "'")
public @interface ScCoapServerComponent {}
