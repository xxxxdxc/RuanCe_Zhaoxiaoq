// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg;

import com.sconnect.server.common.msg.aware.DeviceAwareMsg;
import com.sconnect.server.common.msg.aware.TenantAwareMsg;

import java.io.Serializable;

/**
 * @author Andrew Shvayka
 */
public interface ToDeviceActorNotificationMsg extends ScActorMsg, TenantAwareMsg, DeviceAwareMsg, Serializable {

}
