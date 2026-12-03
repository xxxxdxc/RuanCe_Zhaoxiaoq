// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-FileCopyrightText: Modifications Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: Apache-2.0 AND BUSL-1.1
package com.sconnect.server.common.data;

import lombok.Builder;
import lombok.Data;
import com.sconnect.server.common.data.id.HasId;
import com.sconnect.server.common.data.wl.WhiteLabeling;

import java.util.List;
import java.util.Map;

@Data
@Builder
public class ScImageDeleteResult {

    private boolean success;
    private List<WhiteLabeling> whiteLabelingList;
    private Map<String, List<? extends HasId<?>>> references;

}
