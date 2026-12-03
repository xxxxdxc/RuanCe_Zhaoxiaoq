// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.cf.configuration.geofencing;

public sealed interface GeofencingEvent
        permits GeofencingTransitionEvent, GeofencingPresenceStatus { }
