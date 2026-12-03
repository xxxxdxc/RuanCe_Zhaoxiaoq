// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.cf.ctx.state.geofencing;

import jakarta.annotation.Nullable;
import com.sconnect.server.common.data.cf.configuration.geofencing.GeofencingPresenceStatus;
import com.sconnect.server.common.data.cf.configuration.geofencing.GeofencingTransitionEvent;

public record GeofencingEvalResult(@Nullable GeofencingTransitionEvent transition,
                                   GeofencingPresenceStatus status) {
}
