// SPDX-FileCopyrightText: Copyright The ThingsBoard Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.data.edgequery;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import static org.apache.commons.lang3.BooleanUtils.toBooleanDefaultIfNull;

@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class EdgeQueryState {

    private Boolean edgeQueryReady;
    @Setter
    private EdgeQuerySyncStatus syncStatus;
    @Setter
    private EdgeQueryApiMode apiMode;

    public boolean updateEdgeQueryReady(boolean ready) {
        boolean changed = toBooleanDefaultIfNull(this.edgeQueryReady, false) != ready;
        this.edgeQueryReady = ready;
        return changed;
    }

    @JsonIgnore
    public boolean isApiReady() {
        return toBooleanDefaultIfNull(edgeQueryReady, false) && syncStatus == EdgeQuerySyncStatus.FINISHED;
    }

    @JsonIgnore
    public boolean isApiEnabled() {
        return apiMode != null && (apiMode == EdgeQueryApiMode.ENABLED || apiMode == EdgeQueryApiMode.AUTO_ENABLED);
    }

    @Override
    public String toString() {
        return '[' +
               "EDGEQUERY ready: " + edgeQueryReady +
               ", sync status: " + syncStatus +
               ", API mode: " + apiMode +
               ']';
    }

    public enum EdgeQuerySyncStatus {
        REQUESTED,
        STARTED,
        FINISHED,
        FAILED
    }

    public enum EdgeQueryApiMode {
        ENABLED,
        AUTO_ENABLED,
        DISABLED,
        AUTO_DISABLED
    }

}
