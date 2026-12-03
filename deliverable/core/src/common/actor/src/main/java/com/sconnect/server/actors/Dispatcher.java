// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.actors;

import lombok.Data;

import java.util.concurrent.ExecutorService;

@Data
class Dispatcher {

    private final String dispatcherId;
    private final ExecutorService executor;

}
