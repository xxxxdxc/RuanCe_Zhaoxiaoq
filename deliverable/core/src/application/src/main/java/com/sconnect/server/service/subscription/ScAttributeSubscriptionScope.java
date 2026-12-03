// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.subscription;

import com.sconnect.server.common.data.AttributeScope;

public enum ScAttributeSubscriptionScope {

    ANY_SCOPE(),
    CLIENT_SCOPE(AttributeScope.CLIENT_SCOPE),
    SHARED_SCOPE(AttributeScope.SHARED_SCOPE),
    SERVER_SCOPE(AttributeScope.SERVER_SCOPE);

    private final AttributeScope attributeScope;

    ScAttributeSubscriptionScope() {
        this.attributeScope = null;
    }

    ScAttributeSubscriptionScope(AttributeScope attributeScope) {
        this.attributeScope = attributeScope;
    }

    public AttributeScope getAttributeScope() {
        return attributeScope;
    }

    public static ScAttributeSubscriptionScope of(AttributeScope attributeScope) {
        for (ScAttributeSubscriptionScope scope : ScAttributeSubscriptionScope.values()) {
            if (attributeScope == scope.getAttributeScope()) {
                return scope;
            }
        }
        throw new IllegalArgumentException("Unknown AttributeScope: " + attributeScope.name());
    }


}
