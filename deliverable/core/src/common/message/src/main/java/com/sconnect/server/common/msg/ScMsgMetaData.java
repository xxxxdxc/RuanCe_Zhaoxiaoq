// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.server.common.msg;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Data
public final class ScMsgMetaData implements Serializable {

    public static final ScMsgMetaData EMPTY = new ScMsgMetaData(0);

    private final Map<String, String> data;

    public ScMsgMetaData() {
        data = new ConcurrentHashMap<>();
    }

    public ScMsgMetaData(Map<String, String> data) {
        this.data = new ConcurrentHashMap<>();
        data.forEach(this::putValue);
    }

    /**
     * Internal constructor to create immutable ScMsgMetaData.EMPTY
     * */
    private ScMsgMetaData(int ignored) {
        data = Collections.emptyMap();
    }

    public String getValue(String key) {
        return data.get(key);
    }

    public void putValue(String key, String value) {
        if (key != null && value != null) {
            data.put(key, value);
        }
    }

    public Map<String, String> values() {
        return new HashMap<>(data);
    }

    public ScMsgMetaData copy() {
        return new ScMsgMetaData(data);
    }

    @JsonIgnore
    public boolean isEmpty() {
        return data == null || data.isEmpty();
    }

}
