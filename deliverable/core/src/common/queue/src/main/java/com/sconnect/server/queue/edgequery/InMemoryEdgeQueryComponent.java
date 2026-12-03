// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.queue.edgequery;

import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;

import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import com.sconnect.server.common.msg.queue.ScServiceTypes;

@Inherited
@Retention(RetentionPolicy.RUNTIME)
@ConditionalOnExpression("'${queue.edgeQuery.sync.enabled:true}'=='true' && '${service.type:null}'=='" + ScServiceTypes.MONOLITH + "' && '${queue.edgeQuery.mode:null}'=='local' && '${queue.type:null}'=='in-memory'")
public @interface InMemoryEdgeQueryComponent {}
