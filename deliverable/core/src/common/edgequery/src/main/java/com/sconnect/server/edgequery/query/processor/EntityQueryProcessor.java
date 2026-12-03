// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.edgequery.query.processor;

import com.sconnect.server.edgequery.query.SortableEntityData;

import java.util.List;

public interface EntityQueryProcessor {

    List<SortableEntityData> processQuery();

    long count();

}
