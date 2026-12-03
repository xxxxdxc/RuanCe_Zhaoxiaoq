// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.aware;

import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.msg.ScActorMsg;
import com.sconnect.server.common.msg.ScMsg;

public interface RuleChainAwareMsg extends ScActorMsg {

	RuleChainId getRuleChainId();

	ScMsg getMsg();
	
}
