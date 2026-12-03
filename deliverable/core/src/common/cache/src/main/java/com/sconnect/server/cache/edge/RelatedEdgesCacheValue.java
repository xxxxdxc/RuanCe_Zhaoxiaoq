// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.cache.edge;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.sconnect.server.common.data.id.EdgeId;
import com.sconnect.server.common.data.page.PageData;

import java.io.Serial;
import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RelatedEdgesCacheValue implements Serializable {

    @Serial
    private static final long serialVersionUID = -2765080094748518572L;

    private PageData<EdgeId> pageData;

}
