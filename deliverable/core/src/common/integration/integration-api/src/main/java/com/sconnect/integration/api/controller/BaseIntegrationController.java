// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.controller;

import org.springframework.beans.factory.annotation.Autowired;
import com.sconnect.integration.api.IntegrationControllerApi;

public class BaseIntegrationController {

    @Autowired(required = false)
    protected IntegrationControllerApi api;

}
