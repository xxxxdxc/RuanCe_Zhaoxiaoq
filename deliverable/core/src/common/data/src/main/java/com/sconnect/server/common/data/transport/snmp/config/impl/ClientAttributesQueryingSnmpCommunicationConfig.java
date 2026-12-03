// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.transport.snmp.config.impl;

import com.sconnect.server.common.data.transport.snmp.SnmpCommunicationSpec;
import com.sconnect.server.common.data.transport.snmp.config.RepeatingQueryingSnmpCommunicationConfig;

public class ClientAttributesQueryingSnmpCommunicationConfig extends RepeatingQueryingSnmpCommunicationConfig {

    private static final long serialVersionUID = 536740834893462914L;

    @Override
    public SnmpCommunicationSpec getSpec() {
        return SnmpCommunicationSpec.CLIENT_ATTRIBUTES_QUERYING;
    }

}
