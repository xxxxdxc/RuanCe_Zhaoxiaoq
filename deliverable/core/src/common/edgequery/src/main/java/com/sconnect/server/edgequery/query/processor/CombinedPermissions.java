// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.edgequery.query.processor;

import lombok.Data;

@Data
public class CombinedPermissions implements Permissions {
    private final boolean read;
    private final boolean readAttrs;
    private final boolean readTs;
}
