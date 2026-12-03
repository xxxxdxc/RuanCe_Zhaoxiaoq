// SPDX-FileCopyrightText: Copyright SConnect, Inc.
// SPDX-License-Identifier: BUSL-1.1
package com.sconnect.server.report.renderer.chart;

import lombok.Data;
import org.jfree.chart.axis.ValueAxis;
import org.jfree.chart.ui.RectangleEdge;
import org.jfree.data.Range;
import com.sconnect.server.report.context.chart.TsChartRangeItem;

import java.awt.Color;
import java.awt.Paint;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static com.sconnect.server.report.renderer.chart.ChartUtils.createFillPaint;
import static com.sconnect.server.report.util.ColorUtils.safeParseCssColor;

@Data
public class ScVisualMap {

    private final Paint outOfRangePaint;
    private final Paint outOfRangeFillPaint;
    private final List<ScVisualMapPiece> pieces;

    public ScVisualMap(String outOfRangeColor, List<TsChartRangeItem> rangeItems, boolean fillArea, float fillAreaOpacity) {
        Color outOfRangePaint = safeParseCssColor(outOfRangeColor);
        this.outOfRangePaint = outOfRangePaint;
        this.outOfRangeFillPaint = createFillPaint(fillArea, fillAreaOpacity, outOfRangePaint);
        this.pieces = rangeItems.stream().map(TsChartRangeItem::getPiece).toList();
        this.pieces.forEach(p -> p.setupPaints(fillArea, fillAreaOpacity));
    }

    public boolean isEmpty() {
        return pieces.isEmpty();
    }

    public List<ScVisualMapArea> calculateAreas(ValueAxis rangeAxis, Rectangle2D dataArea) {
        List<ScVisualMapArea> areas = new ArrayList<>();
        Range range = rangeAxis.getRange();
        double lower = range.getLowerBound();
        double upper = range.getUpperBound();
        double currentLower = lower;
        while (currentLower < upper) {
            double finalCurrentLower = currentLower;
            double currentUpper;
            Paint paint;
            Paint fillPaint;
            Optional<ScVisualMapPiece> piece = pieces.stream().filter(p -> p.matchLower(finalCurrentLower)).findFirst();
            if (piece.isPresent()) {
                ScVisualMapPiece pieceData = piece.get();
                currentUpper = pieceData.getUpper(upper);
                paint = pieceData.getPaint();
                fillPaint = pieceData.getFillPaint();
            } else {
                paint = this.outOfRangePaint;
                fillPaint = this.outOfRangeFillPaint;
                Optional<ScVisualMapPiece> nextPiece = pieces.stream().filter(p -> p.greaterLower(finalCurrentLower)).findFirst();
                if (nextPiece.isPresent()) {
                    ScVisualMapPiece pieceData = nextPiece.get();
                    currentUpper = pieceData.getNearestUpper(upper);
                } else {
                    currentUpper = upper;
                }
            }
            double bottomY = rangeAxis.valueToJava2D(currentLower, dataArea, RectangleEdge.LEFT);
            double topY = rangeAxis.valueToJava2D(currentUpper, dataArea, RectangleEdge.LEFT);
            Rectangle2D area = new Rectangle2D.Double(dataArea.getX(), topY, dataArea.getWidth(), bottomY - topY);
            ScVisualMapArea mapArea = new ScVisualMapArea(paint, fillPaint, area);
            areas.add(mapArea);
            currentLower = currentUpper;
        }
        return areas;
    }

    public Paint lookupPaint(double value) {
        Optional<ScVisualMapPiece> piece = pieces.stream().filter(p -> p.matchValue(value)).findFirst();
        if (piece.isPresent()) {
            ScVisualMapPiece pieceData = piece.get();
            return pieceData.getPaint();
        } else {
            return outOfRangePaint;
        }
    }
}
