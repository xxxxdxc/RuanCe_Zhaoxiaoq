// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-FileCopyrightText: Modifications Copyright SConnect, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.edgequery.data;

import com.sconnect.server.common.data.AttributeScope;
import com.sconnect.server.common.data.EntityType;
import com.sconnect.server.common.data.edgequery.fields.EntityFields;
import com.sconnect.server.common.data.permission.QueryContext;
import com.sconnect.server.common.data.query.EntityKeyType;
import com.sconnect.server.common.data.edgequery.DataPoint;
import com.sconnect.server.edgequery.query.DataKey;
import com.sconnect.server.edgequery.repo.TenantRepo;

import java.util.UUID;

public interface EntityData<T extends EntityFields> {

    UUID getId();

    EntityType getEntityType();

    UUID getCustomerId();

    UUID getPermissionCustomerId();

    void setCustomerId(UUID customerId);

    void setRepo(TenantRepo repo);

    T getFields();

    void setFields(T fields);

    DataPoint getAttr(Integer keyId, EntityKeyType entityKeyType);

    boolean putAttr(Integer keyId, AttributeScope scope, DataPoint value);

    boolean removeAttr(Integer keyId, AttributeScope scope);

    DataPoint getTs(Integer keyId);

    boolean putTs(Integer keyId, DataPoint value);

    boolean removeTs(Integer keyId);

    String getOwnerName();

    String getOwnerType();

    DataPoint getDataPoint(DataKey key, QueryContext queryContext);

    String getField(String name);

    boolean isEmpty();

}
