// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data;

import com.fasterxml.jackson.databind.JsonNode;

public interface HasAdditionalInfo {

    JsonNode getAdditionalInfo();

}
