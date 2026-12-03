// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.data;

import lombok.ToString;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edgequery.fields.AssetFields;

import java.util.UUID;

@ToString(callSuper = true)
public class AssetData extends ProfileAwareData<AssetFields> {

    public AssetData(UUID id) {
        super(id);
    }

    @Override
    public EntityType getEntityType() {
        return EntityType.ASSET;
    }

}
