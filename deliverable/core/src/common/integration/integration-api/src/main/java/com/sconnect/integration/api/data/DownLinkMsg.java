// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.integration.api.data;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import com.sconnect.server.common.msg.ScMsg;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

@Data
public class DownLinkMsg implements Serializable {

    private final List<ScMsg> msgs = new ArrayList<>();

    public static DownLinkMsg from(IntegrationDownlinkMsg msg) {
        return merge(new DownLinkMsg(), msg);
    }

    public static DownLinkMsg merge(DownLinkMsg result, IntegrationDownlinkMsg msg) {
        result.getMsgs().clear();
        result.getMsgs().add(msg.getScMsg());
        return result;
    }

    @JsonIgnore
    public boolean isEmpty() {
        return msgs.isEmpty();
    }
}
