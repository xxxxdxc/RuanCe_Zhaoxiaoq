// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.sql.widget;

import org.springframework.data.jpa.repository.JpaRepository;
import com.sconnect.server.dao.model.sql.WidgetsBundleWidgetCompositeKey;
import com.sconnect.server.dao.model.sql.WidgetsBundleWidgetEntity;

import java.util.List;
import java.util.UUID;

public interface WidgetsBundleWidgetRepository extends JpaRepository<WidgetsBundleWidgetEntity, WidgetsBundleWidgetCompositeKey> {

    List<WidgetsBundleWidgetEntity> findAllByWidgetsBundleId(UUID widgetsBundleId);

}
