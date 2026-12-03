// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg;

/**
 * Created by ashvayka on 15.03.18.
 */
public enum ScMsgDataType {

    // Do not change ordering. We use ordinal to save some bytes on serialization
    JSON, TEXT, BINARY;

}
