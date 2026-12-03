// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

public interface ScActorCreator {

    ScActorId createActorId();

    ScActor createActor();

}
