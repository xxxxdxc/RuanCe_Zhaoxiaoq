// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.script.api.scexpression;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.function.Consumer;

import static com.sconnect.script.api.scexpression.ScExpressionCfTsDoubleVal.OBJ_SIZE;

public class ScExpressionCfTsRollingData implements ScExpressionCfObject, Iterable<ScExpressionCfTsMultiDoubleVal> {

    @Getter
    private final ScTimeWindow timeWindow;
    @Getter
    private final List<ScExpressionCfTsMultiDoubleVal> values;

    public ScExpressionCfTsRollingData(ScTimeWindow timeWindow, List<ScExpressionCfTsMultiDoubleVal> values) {
        this.timeWindow = timeWindow;
        this.values = Collections.unmodifiableList(values);
    }

    @Override
    public long memorySize() {
        return 12 + values.size() * OBJ_SIZE;
    }

    @JsonIgnore
    public List<ScExpressionCfTsMultiDoubleVal> getValue() {
        return values;
    }

    @JsonIgnore
    public int getSize() {
        return values.size();
    }

    @Override
    public Iterator<ScExpressionCfTsMultiDoubleVal> iterator() {
        return values.iterator();
    }

}
