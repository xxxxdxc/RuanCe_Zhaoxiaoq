// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data;

import com.sconnect.server.common.data.edgequery.fields.ProfileAwareFields;

import java.util.UUID;

public abstract class ProfileAwareData<T> extends BaseEntityData<ProfileAwareFields> {

    public ProfileAwareData(UUID id) {
        super(id);
    }

}
