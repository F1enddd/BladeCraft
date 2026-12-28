package dev.bladecraft.blade;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class SlashShapeTest {
    private static SlashShape draw(double[]... legs) {
        SlashShape shape = new SlashShape(12, 25, new SlashShape.Point(legs[0][0], legs[0][1]));
        for (int leg = 1; leg < legs.length; leg++) {
            for (int i = 1; i <= 30; i++) {
                double f = i / 30.0, wobble = i == 30 ? 0 : (i % 2) * 3;
                shape.add(new SlashShape.Point(legs[leg - 1][0] + (legs[leg][0] - legs[leg - 1][0]) * f,
                        legs[leg - 1][1] + (legs[leg][1] - legs[leg - 1][1]) * f + wobble));
            }
        }
        return shape;
    }

    @Test void zigzagBecomesStraightLinesWithSharpCorners() {
        List<SlashShape.Point> v = draw(new double[]{400, 20}, new double[]{60, 100},
                new double[]{300, 160}, new double[]{80, 220}).vertices();
        assertEquals(4, v.size());
        assertEquals(60, v.get(1).x(), 6);
        assertEquals(300, v.get(2).x(), 6);
    }

    @Test void reversalAlongTheSameLineIsACorner() {
        assertEquals(3, draw(new double[]{0, 0}, new double[]{200, 0}, new double[]{50, 0}).vertices().size());
    }

    @Test void jitterAloneIsNoCut() {
        assertEquals(1, draw(new double[]{0, 0}, new double[]{8, 2}).vertices().size());
    }

    @Test void severityAccumulates() {
        assertEquals(Severity.WHITE, Severity.of(0, 3, 20));
        assertEquals(Severity.YELLOW, Severity.of(0, 7, 20));
        assertEquals(Severity.RED, Severity.of(14, 7, 20));
    }
}
