// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.edgequery.fields;

import java.util.UUID;

public interface ProfileAwareFields extends EntityFields {

    String getProfileName();

    UUID getProfileId();

}
