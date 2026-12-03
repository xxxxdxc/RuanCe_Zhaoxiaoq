// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.model.sql;

import com.fasterxml.jackson.databind.JsonNode;
import io.hypersistence.utils.hibernate.type.json.JsonBinaryType;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.hibernate.annotations.Type;
import com.sconnect.server.common.data.id.ApiKeyId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.id.UserId;
import com.sconnect.server.common.data.pat.ApiKeyInfo;
import com.sconnect.server.common.data.permission.AuthorityPermissionsInfo;
import com.sconnect.server.dao.model.BaseEntity;
import com.sconnect.server.dao.model.BaseSqlEntity;

import java.util.UUID;

import static com.sconnect.server.dao.model.ModelConstants.API_KEY_DESCRIPTION_COLUMN_NAME;
import static com.sconnect.server.dao.model.ModelConstants.API_KEY_ENABLED_COLUMN_NAME;
import static com.sconnect.server.dao.model.ModelConstants.API_KEY_EXPIRATION_TIME_COLUMN_NAME;
import static com.sconnect.server.dao.model.ModelConstants.API_KEY_INTERNAL_COLUMN_NAME;
import static com.sconnect.server.dao.model.ModelConstants.API_KEY_PERMISSIONS_COLUMN_NAME;
import static com.sconnect.server.dao.model.ModelConstants.API_KEY_TENANT_ID_COLUMN_NAME;
import static com.sconnect.server.dao.model.ModelConstants.API_KEY_USER_ID_COLUMN_NAME;

@Data
@EqualsAndHashCode(callSuper = true)
@MappedSuperclass
public abstract class AbstractApiKeyInfoEntity<T extends ApiKeyInfo> extends BaseSqlEntity<T> implements BaseEntity<T> {

    @Column(name = API_KEY_TENANT_ID_COLUMN_NAME)
    private UUID tenantId;

    @Column(name = API_KEY_USER_ID_COLUMN_NAME)
    private UUID userId;

    @Column(name = API_KEY_EXPIRATION_TIME_COLUMN_NAME)
    private long expirationTime;

    @Column(name = API_KEY_ENABLED_COLUMN_NAME)
    private boolean enabled;

    @Column(name = API_KEY_DESCRIPTION_COLUMN_NAME)
    private String description;

    @Column(name = API_KEY_INTERNAL_COLUMN_NAME)
    private boolean internal;

    @Type(JsonBinaryType.class)
    @Column(name = API_KEY_PERMISSIONS_COLUMN_NAME, columnDefinition = "json")
    private JsonNode permissions;

    public AbstractApiKeyInfoEntity() {
        super();
    }

    public AbstractApiKeyInfoEntity(ApiKeyInfo apiKeyInfo) {
        super(apiKeyInfo);
        this.tenantId = apiKeyInfo.getTenantId().getId();
        this.userId = apiKeyInfo.getUserId().getId();
        this.expirationTime = apiKeyInfo.getExpirationTime();
        this.description = apiKeyInfo.getDescription();
        this.enabled = apiKeyInfo.isEnabled();
        this.internal = apiKeyInfo.isInternal();
        this.permissions = toJson(apiKeyInfo.getPermissions());
    }

    protected ApiKeyInfo toApiKeyInfo() {
        ApiKeyInfo apiKeyInfo = new ApiKeyInfo(new ApiKeyId(getUuid()));
        apiKeyInfo.setCreatedTime(createdTime);
        apiKeyInfo.setTenantId(TenantId.fromUUID(tenantId));
        apiKeyInfo.setUserId(new UserId(userId));
        apiKeyInfo.setEnabled(enabled);
        apiKeyInfo.setExpirationTime(expirationTime);
        apiKeyInfo.setDescription(description);
        apiKeyInfo.setInternal(internal);
        apiKeyInfo.setPermissions(fromJson(permissions, AuthorityPermissionsInfo.class));
        return apiKeyInfo;
    }

}
