// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.api;

import com.sconnect.server.common.data.exception.SconnectException;
import com.sconnect.server.common.data.id.CustomerId;
import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.data.sms.config.TestSmsRequest;

public interface SmsService {

    void sendSms(TenantId tenantId, CustomerId customerId, String[] numbersTo, String message) throws SconnectException;

    void sendTestSms(TenantId tenantId, TestSmsRequest testSmsRequest) throws SconnectException;

    boolean isConfigured(TenantId tenantId);

}
