// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.aware;

import com.sconnect.server.common.data.id.CustomerId;

public interface CustomerAwareMsg {

	CustomerId getCustomerId();
	
}
