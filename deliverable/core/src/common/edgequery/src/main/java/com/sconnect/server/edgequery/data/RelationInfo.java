// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data;

import lombok.Data;

@Data
public class RelationInfo {

    private final String type;
    private final EntityData<?> target;

}
