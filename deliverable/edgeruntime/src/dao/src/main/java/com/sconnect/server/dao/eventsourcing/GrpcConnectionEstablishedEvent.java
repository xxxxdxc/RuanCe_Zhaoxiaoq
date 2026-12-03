// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.eventsourcing;

public class GrpcConnectionEstablishedEvent {

    public static final GrpcConnectionEstablishedEvent INSTANCE = new GrpcConnectionEstablishedEvent();

    private GrpcConnectionEstablishedEvent() {}
}
