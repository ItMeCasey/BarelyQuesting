package com.itmecasey.barelyquesting;

import com.itmecasey.barelyquesting.core.model.Chapter;
import com.itmecasey.barelyquesting.ui.LinePath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LinePathTest {
    @Test
    void everyStyleRunsFromEdgeToEdgeInEveryDirection() {
        int[][] targets = {{100, 0}, {-100, 0}, {0, 100}, {0, -100}, {100, 60}, {-100, 60}, {40, -100}, {-10, 100}};
        for (String style : LinePath.STYLES) {
            for (int[] b : targets) {
                double[] p = LinePath.points(style, 0, 0, b[0], b[1], 13);
                String what = style + " to " + b[0] + "," + b[1];
                assertTrue(p.length >= 4, what);
                assertEquals(13, Math.max(Math.abs(p[0]), Math.abs(p[1])), 0.001, what + " starts on the first node's edge");
                int n = p.length;
                assertEquals(13, Math.max(Math.abs(p[n - 2] - b[0]), Math.abs(p[n - 1] - b[1])), 0.001, what + " ends on the second's");
            }
        }
        assertEquals(0, LinePath.points("curved", 0, 0, 20, 5, 13).length, "touching nodes have no line");
    }

    @Test
    void squareStaysOnTheAxesAndStraightIsOneSegment() {
        double[] p = LinePath.points("square", 0, 0, 100, 60, 13);
        for (int i = 2; i < p.length; i += 2) {
            assertTrue(p[i] == p[i - 2] || p[i + 1] == p[i - 1]);
        }
        assertEquals(4, LinePath.points("straight", 0, 0, 100, 60, 13).length);
        assertEquals("square", LinePath.style("wiggly"));
    }

    @Test
    void arrowsPointAlongTheLine() {
        RecordingGfx g = new RecordingGfx(200, 200);
        LinePath.draw(g, LinePath.points("straight", 0, 0, 0, 126, 13), 4, 0xFF6A6A80, -50, -50, 300, 300);
        assertEquals(1 + 20 * 2, g.lines.size(), "one band, and arrows of two strokes all along its 100 pixels");
        for (double[] stroke : g.lines.subList(1, g.lines.size())) {
            assertTrue(stroke[3] > stroke[1], "the tip is further down the line than the tail");
        }
    }

    @Test
    void theStyleIsSavedWithTheChapter() {
        Chapter c = new Chapter("a");
        c.lines = "curved";
        c.lineColor = "#4AA3DF";
        assertEquals("#4AA3DF", Chapter.fromJson(c.toJson()).lineColor);
        com.itmecasey.barelyquesting.core.model.Quest q = new com.itmecasey.barelyquesting.core.model.Quest("q");
        q.lineColor = "#E05252";
        assertEquals("#E05252", q.copy().lineColor);
        assertEquals(0xFF4AA3DF, LinePath.color("#4AA3DF"));
        assertEquals(null, LinePath.color("blue"));
        assertEquals("curved", Chapter.fromJson(c.toJson()).lines);
    }
}
