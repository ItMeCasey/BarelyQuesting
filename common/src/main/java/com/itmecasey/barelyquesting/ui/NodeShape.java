package com.itmecasey.barelyquesting.ui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The frames a quest can have on the graph. {@code tile} is the theme's own; the others are drawn here in the theme's colors. */
public final class NodeShape {
    public static final String TILE = "tile";
    public static final List<String> ALL = List.of(TILE, "plaque", "ticket", "crest", "banner", "burst");

    /** Runs of pixels as x, y, width: the border's, then the inside's. */
    private record Runs(int[] border, int[] inside) {
    }

    private static final Map<String, Runs> CACHE = new HashMap<>();

    private NodeShape() {
    }

    /** Whether the point (0 to 1 both ways, from the top left) belongs to the shape. */
    public static boolean inside(String shape, double u, double v) {
        double x = Math.abs(u - 0.5);
        switch (shape) {
            case "plaque": {
                // corners scooped out
                double dx = 0.5 - x;
                double dy = 0.5 - Math.abs(v - 0.5);
                return dx * dx + dy * dy > 0.2 * 0.2;
            }
            case "ticket": {
                // a bite out of each side
                double dx = 0.5 - x;
                double dy = v - 0.5;
                return v > 0.1 && v < 0.9 && dx * dx + dy * dy > 0.13 * 0.13;
            }
            case "crest":
                // a shield
                return v < 0.55 ? x < 0.45 : x < 0.45 * Math.sqrt(Math.max(0, 1 - Math.pow((v - 0.55) / 0.45, 2)));
            case "banner":
                // a pennant with a cut below
                return x < 0.42 && v < 0.78 + x * 0.5;
            case "burst": {
                double dx = u - 0.5;
                double dy = v - 0.5;
                double wave = Math.cos(Math.atan2(dy, dx) * 12);
                return Math.sqrt(dx * dx + dy * dy) < 0.455 + 0.045 * wave;
            }
            default:
                return true;
        }
    }

    private static Runs runs(String shape, int size) {
        return CACHE.computeIfAbsent(shape + size, k -> {
            boolean[][] in = new boolean[size + 2][size + 2];
            for (int y = 0; y < size; y++) {
                for (int x = 0; x < size; x++) {
                    in[y + 1][x + 1] = inside(shape, (x + 0.5) / size, (y + 0.5) / size);
                }
            }
            List<int[]> border = new ArrayList<>();
            List<int[]> inner = new ArrayList<>();
            for (int y = 1; y <= size; y++) {
                int start = 1;
                int kind = 0;
                for (int x = 1; x <= size + 1; x++) {
                    int now = x > size || !in[y][x] ? 0 : in[y - 1][x] && in[y + 1][x] && in[y][x - 1] && in[y][x + 1] ? 2 : 1;
                    if (now != kind) {
                        if (kind != 0) {
                            (kind == 1 ? border : inner).add(new int[] {start - 1, y - 1, x - start});
                        }
                        kind = now;
                        start = x;
                    }
                }
            }
            return new Runs(flat(border), flat(inner));
        });
    }

    private static int[] flat(List<int[]> runs) {
        int[] out = new int[runs.size() * 3];
        for (int i = 0; i < out.length; i++) {
            out[i] = runs.get(i / 3)[i % 3];
        }
        return out;
    }

    public static void draw(Gfx g, String shape, int x, int y, int size, int fill, int border) {
        Runs r = runs(shape, size);
        fill(g, r.inside, x, y, fill);
        fill(g, r.border, x, y, border);
    }

    private static void fill(Gfx g, int[] runs, int x, int y, int color) {
        for (int i = 0; i < runs.length; i += 3) {
            g.fill(x + runs[i], y + runs[i + 1], runs[i + 2], 1, color);
        }
    }
}
