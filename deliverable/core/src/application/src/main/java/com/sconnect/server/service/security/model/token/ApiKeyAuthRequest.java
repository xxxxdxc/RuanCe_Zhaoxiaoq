// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.service.security.model.token;

import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.UserId;

public record ApiKeyAuthRequest(String apiKey, UserId userId, CustomerId customerId) {}
