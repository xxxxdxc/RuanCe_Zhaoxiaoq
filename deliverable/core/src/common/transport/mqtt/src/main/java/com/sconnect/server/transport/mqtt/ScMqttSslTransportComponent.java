// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.mqtt;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;

import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

/**
 * Same as @ScMqttTransportComponent with additional condition by `transport.mqtt.ssl.enabled == true`
 */

@Inherited
@Retention(RetentionPolicy.RUNTIME)
@ConditionalOnExpression("'${transport.mqtt.ssl.enabled:false}'=='true' && ('${service.type:null}'=='" + ScServiceTypes.TRANSPORT + "' || ('${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' && '${transport.api_enabled:true}'=='true' && '${transport.mqtt.enabled:true}'=='true'))")
public @interface ScMqttSslTransportComponent {}
