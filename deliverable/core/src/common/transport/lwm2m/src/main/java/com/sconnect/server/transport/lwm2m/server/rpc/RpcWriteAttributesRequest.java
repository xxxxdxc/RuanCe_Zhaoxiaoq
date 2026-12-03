// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.transport.lwm2m.server.rpc;

import lombok.Data;
import lombok.EqualsAndHashCode;
import com.sconnect.server.common.data.device.profile.lwm2m.ObjectAttributes;

@Data
@EqualsAndHashCode(callSuper = true)
public class RpcWriteAttributesRequest extends LwM2MRpcRequestHeader {

    private ObjectAttributes attributes;

}
