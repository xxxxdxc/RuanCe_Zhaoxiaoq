// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.rule.engine.api;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.id.BlobEntityId;
import com.sconnect.server.common.data.id.ReportId;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class ScEmail {

    private final String from;
    private final String to;
    private final String cc;
    private final String bcc;
    private final String subject;
    private final String body;
    private final List<BlobEntityId> attachments;
    private final List<ReportId> reports;
    private final Map<String, String> images;
    private final boolean html;

}
