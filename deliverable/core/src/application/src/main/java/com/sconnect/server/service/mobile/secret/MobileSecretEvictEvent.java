// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.mobile.secret;

import lombok.Data;

@Data
public class MobileSecretEvictEvent {

    private final String secret;

}
