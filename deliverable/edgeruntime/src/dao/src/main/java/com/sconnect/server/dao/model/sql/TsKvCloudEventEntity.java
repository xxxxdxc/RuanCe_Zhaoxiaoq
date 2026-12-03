// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.dao.model.sql;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import com.sconnect.server.common.data.cloud.CloudEvent;

import static com.sconnect.server.dao.model.ModelConstants.TS_KV_CLOUD_EVENT_COLUMN_FAMILY_NAME;

@Entity
@Table(name = TS_KV_CLOUD_EVENT_COLUMN_FAMILY_NAME)
public class TsKvCloudEventEntity extends AbstractCloudEventEntity {

    public TsKvCloudEventEntity() {
        super();
    }

    public TsKvCloudEventEntity(CloudEvent cloudEvent) {
        super(cloudEvent);
    }

    @Override
    public CloudEvent toData() {
        return super.toData();
    }

}
