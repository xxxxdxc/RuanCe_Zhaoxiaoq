// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.dao.oauth2;

import lombok.Data;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;

import java.util.List;

@Data
public class OAuth2User {
    private String tenantName;
    private TenantId tenantId;
    private String customerName;
    private CustomerId customerId;
    private String email;
    private String firstName;
    private String lastName;
    private boolean alwaysFullScreen;
    private String defaultDashboardName;

    private List<String> userGroups;
    private String parentCustomerName;
    private CustomerId parentCustomerId;
}
