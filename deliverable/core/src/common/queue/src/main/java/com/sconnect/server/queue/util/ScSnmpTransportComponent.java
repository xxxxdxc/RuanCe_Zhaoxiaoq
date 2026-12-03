// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.util;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Inherited
@ConditionalOnExpression("'${service.type:null}'=='" + ScServiceTypes.TRANSPORT + "' || ('${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' && '${transport.api_enabled:true}'=='true' && '${transport.snmp.enabled}'=='true')")
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface ScSnmpTransportComponent {}
