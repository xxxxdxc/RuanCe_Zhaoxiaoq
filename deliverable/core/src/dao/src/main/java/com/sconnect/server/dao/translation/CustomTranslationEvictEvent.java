// SPDX-FileCopyrightText: Copyright ThingsBoard, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.dao.translation;

import lombok.Data;
import com.sconnect.server.dao.model.sql.CustomTranslationCompositeKey;

@Data
public class CustomTranslationEvictEvent {
    private final CustomTranslationCompositeKey key;
}
