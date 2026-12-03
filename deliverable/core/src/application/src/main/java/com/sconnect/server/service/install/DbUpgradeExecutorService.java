// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.service.install;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import com.sconnect.server.service.executors.DbCallbackExecutorService;

@Component
@Profile("install")
public class DbUpgradeExecutorService extends DbCallbackExecutorService {

}
