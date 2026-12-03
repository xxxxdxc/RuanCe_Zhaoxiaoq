// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.aware;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.queue.ScCallback;

public interface TenantAwareMsg extends ScActorMsg {

	TenantId getTenantId();

	default ScCallback getCallback() {
		return ScCallback.EMPTY;
	}

}
