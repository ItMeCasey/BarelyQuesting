package com.itmecasey.barelyquesting.ui;

import java.util.List;

/** The route of a dependency line between two quests, as points on the screen, and how it is drawn: a band with a faint texture of arrows. */
public final class LinePath {
    public static final List<String> STYLES = List.of("square", "straight", "curved");
    private static final int CURVE_STEPS = 24;
    /** Distance between two arrows, in line widths. */
    static final double ARROW_GAP = 1.25;

    private LinePath() {
    }

    /** Any unknown or empty style is square. */
    public static String style(String s) {
        return STYLES.contains(s) ? s : "square";
    }

    /** Points as x, y pairs from the edge of the node at a to the edge of the node at b; empty when the nodes touch. */
    public static double[] points(String style, double ax, double ay, double bx, double by, double half) {
        double dx = bx - ax;
        double dy = by - ay;
        if (Math.max(Math.abs(dx), Math.abs(dy)) <= half * 2) {
            return new double[0];
        }
        boolean across = Math.abs(dx) >= Math.abs(dy);
        double sx = Math.signum(dx);
        double sy = Math.signum(dy);
        switch (style(style)) {
            case "straight": {
                // where the line between the centers leaves a square node
                double f = half / Math.max(Math.abs(dx), Math.abs(dy));
                return new double[] {ax + dx * f, ay + dy * f, bx - dx * f, by - dy * f};
            }
            case "curved": {
                double x0 = across ? ax + sx * half : ax;
                double y0 = across ? ay : ay + sy * half;
                double x3 = across ? bx - sx * half : bx;
                double y3 = across ? by : by - sy * half;
                double x1 = across ? (x0 + x3) / 2 : x0;
                double y1 = across ? y0 : (y0 + y3) / 2;
                double x2 = across ? x1 : x3;
                double y2 = across ? y3 : y1;
                double[] out = new double[(CURVE_STEPS + 1) * 2];
                for (int i = 0; i <= CURVE_STEPS; i++) {
                    double t = i / (double) CURVE_STEPS;
                    double u = 1 - t;
                    out[i * 2] = u * u * u * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * x3;
                    out[i * 2 + 1] = u * u * u * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * y3;
                }
                return out;
            }
            default:
                if (Math.abs(dx) > half * 2) {
                    double mid = (ax + bx) / 2;
                    return dy == 0 ? new double[] {ax + sx * half, ay, bx - sx * half, by}
                            : new double[] {ax + sx * half, ay, mid, ay, mid, by, bx - sx * half, by};
                }
                double mid = (ay + by) / 2;
                return dx == 0 ? new double[] {ax, ay + sy * half, bx, by - sy * half}
                        : new double[] {ax, ay + sy * half, ax, mid, bx, mid, bx, by - sy * half};
        }
    }

    /** {@code #RRGGBB} as an opaque color, or null when the text is not one. */
    public static Integer color(String hex) {
        return hex != null && hex.matches("#[0-9a-fA-F]{6}") ? Integer.valueOf(0xFF000000 | Integer.parseInt(hex.substring(1), 16)) : null;
    }

    /** A chosen color on a line that is not done yet: the same hue, dimmed. */
    public static int dim(int c) {
        return c & 0xFF000000 | (c >> 16 & 0xFF) / 2 << 16 | (c >> 8 & 0xFF) / 2 << 8 | (c & 0xFF) / 2;
    }

    /** Draws the band and a row of arrows along all of it, pointing the way the path runs. Arrows outside the view box are skipped. */
    public static void draw(Gfx g, double[] p, double thickness, int color, int viewX, int viewY, int viewW, int viewH) {
        int n = p.length / 2;
        if (n < 2) {
            return;
        }
        // Segments run past each bend so the corner is filled: a full half band for a right angle, a hair for a curve.
        double past = n == 4 ? thickness / 2 : n > 4 ? 0.25 : 0;
        double total = 0;
        for (int i = 1; i < n; i++) {
            double dx = p[i * 2] - p[i * 2 - 2];
            double dy = p[i * 2 + 1] - p[i * 2 - 1];
            double len = Math.hypot(dx, dy);
            total += len;
            if (len < 0.001) {
                continue;
            }
            double ux = dx / len;
            double uy = dy / len;
            double s = i > 1 ? past : 0;
            double e = i < n - 1 ? past : 0;
            g.line(p[i * 2 - 2] - ux * s, p[i * 2 - 1] - uy * s, p[i * 2] + ux * e, p[i * 2 + 1] + uy * e, thickness, color);
        }
        int arrows = Math.max(1, (int) (total / (thickness * ARROW_GAP)));
        double every = total / arrows;
        double next = every / 2;
        double at = 0;
        int shade = arrowColor(color);
        for (int i = 1; i < n; i++) {
            double x = p[i * 2 - 2];
            double y = p[i * 2 - 1];
            double len = Math.hypot(p[i * 2] - x, p[i * 2 + 1] - y);
            while (len > 0.001 && next <= at + len) {
                double ux = (p[i * 2] - x) / len;
                double uy = (p[i * 2 + 1] - y) / len;
                double tipX = x + ux * (next - at) + ux * thickness / 4;
                double tipY = y + uy * (next - at) + uy * thickness / 4;
                next += every;
                if (tipX < viewX || tipY < viewY || tipX > viewX + viewW || tipY > viewY + viewH) {
                    continue;
                }
                double r = thickness * 0.4;
                double stroke = Math.max(0.5, thickness / 4);
                g.line(tipX - ux * r - uy * r, tipY - uy * r + ux * r, tipX, tipY, stroke, shade);
                g.line(tipX - ux * r + uy * r, tipY - uy * r - ux * r, tipX, tipY, stroke, shade);
            }
            at += len;
        }
    }

    /** See-through white on a dark band, see-through black on a light one. */
    static int arrowColor(int band) {
        int light = ((band >> 16 & 0xFF) * 3 + (band >> 8 & 0xFF) * 6 + (band & 0xFF)) / 10;
        return light > 140 ? 0x38000000 : 0x38FFFFFF;
    }
}
