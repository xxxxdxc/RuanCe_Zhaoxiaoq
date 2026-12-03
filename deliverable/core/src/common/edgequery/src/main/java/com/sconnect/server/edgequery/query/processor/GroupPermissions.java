// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.edgequery.query.processor;

import lombok.Data;

import java.util.UUID;

@Data
public class GroupPermissions implements Permissions {

    protected final UUID groupId;
    protected final boolean readAttrs;
    protected final boolean readTs;

}
