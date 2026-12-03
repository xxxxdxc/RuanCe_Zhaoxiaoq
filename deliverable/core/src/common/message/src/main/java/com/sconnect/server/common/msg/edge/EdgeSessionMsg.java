// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg.edge;

import com.sconnect.server.common.data.id.TenantId;
import com.sconnect.server.common.msg.MsgType;

import java.io.Serializable;

public interface EdgeSessionMsg extends Serializable {

    TenantId getTenantId();

    MsgType getMsgType();

}
