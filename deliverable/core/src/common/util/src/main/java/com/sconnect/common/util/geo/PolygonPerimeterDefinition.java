// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.common.util.geo;

import lombok.Data;

@Data
public class PolygonPerimeterDefinition implements PerimeterDefinition {

    private final String polygonDefinition;

    public PolygonPerimeterDefinition(String polygonDefinition) {
        this.polygonDefinition = polygonDefinition;
    }

    public String getPolygonDefinition() {
        return polygonDefinition;
    }

    @Override
    public PerimeterType getType() {
        return PerimeterType.POLYGON;
    }

    @Override
    public boolean checkMatches(Coordinates entityCoordinates) {
        return GeoUtil.contains(polygonDefinition, entityCoordinates);
    }

}
