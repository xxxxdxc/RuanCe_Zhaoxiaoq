// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg;

import org.junit.jupiter.api.Test;
import com.sconnect.server.common.data.JavaSerDesUtil;
import com.sconnect.server.common.data.id.RuleChainId;
import com.sconnect.server.common.data.id.RuleNodeId;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ScMsgProcessingStackItemTest {

    @Test
    void testSerialization() {
        ScMsgProcessingStackItem item = new ScMsgProcessingStackItem(new RuleChainId(UUID.randomUUID()), new RuleNodeId(UUID.randomUUID()));
        byte[] bytes = JavaSerDesUtil.encode(item);
        ScMsgProcessingStackItem itemDecoded = JavaSerDesUtil.decode(bytes);
        assertThat(item).isEqualTo(itemDecoded);
    }

}
