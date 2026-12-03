// SPDX-FileCopyrightText: Copyright The SConnect Authors
// SPDX-License-Identifier: Apache-2.0
package com.sconnect.common.util.geo;

import lombok.Data;

@Data
public class CirclePerimeterDefinition implements PerimeterDefinition {

    private final Double latitude;
    private final Double longitude;
    private final Double radius;

    public CirclePerimeterDefinition(Double latitude, Double longitude, Double radius) {
        this.latitude = latitude;
        this.longitude = longitude;
        this.radius = radius;
    }

    public Double getLatitude() {
        return latitude;
    }

    public Double getLongitude() {
        return longitude;
    }

    public Double getRadius() {
        return radius;
    }

    @Override
    public PerimeterType getType() {
        return PerimeterType.CIRCLE;
    }

    @Override
    public boolean checkMatches(Coordinates entityCoordinates) {
        Coordinates perimeterCoordinates = new Coordinates(latitude, longitude);
        return radius > GeoUtil.distance(entityCoordinates, perimeterCoordinates, RangeUnit.METER);
    }

}
