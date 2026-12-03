// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart.layout;

public class ScContentJustify {

    public static final ScContentJustify NONE
            = new ScContentJustify("HorizontalAlignment.NONE");

    public static final ScContentJustify SPACE_AROUND
            = new ScContentJustify("HorizontalAlignment.SPACE_AROUND");

    private String name;

    private ScContentJustify(String name) {
        this.name = name;
    }

    @Override
    public String toString() {
        return this.name;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof ScContentJustify)) {
            return false;
        }
        final ScContentJustify that = (ScContentJustify) obj;
        if (!this.name.equals(that.name)) {
            return false;
        }
        return true;
    }

    @Override
    public int hashCode() {
        return this.name.hashCode();
    }
}
