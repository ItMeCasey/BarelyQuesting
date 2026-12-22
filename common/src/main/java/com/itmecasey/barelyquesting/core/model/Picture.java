package com.itmecasey.barelyquesting.core.model;

import com.google.gson.JsonObject;
import com.itmecasey.barelyquesting.core.Json;

/**
 * A picture on a chapter's quest graph, drawn behind the lines and quests. {@code x} and {@code y} are the grid position of its center,
 * {@code w} and {@code h} its size in grid cells; all four may be fractions.
 */
public final class Picture {
    /** Texture path, {@code namespace:textures/gui/picture.png}. */
    public String texture;
    public double x;
    public double y;
    public double w = 4;
    public double h = 4;

    public Picture(String texture) {
        this.texture = texture;
    }

    public Picture copy() {
        Picture p = new Picture(texture);
        p.x = x;
        p.y = y;
        p.w = w;
        p.h = h;
        return p;
    }

    public static Picture fromJson(JsonObject o) {
        Picture p = new Picture(Json.str(o, "texture", ""));
        p.x = number(o, "x", 0);
        p.y = number(o, "y", 0);
        p.w = Math.max(0.25, number(o, "w", 4));
        p.h = Math.max(0.25, number(o, "h", 4));
        return p;
    }

    private static double number(JsonObject o, String key, double def) {
        if (!o.has(key) || !o.get(key).isJsonPrimitive()) {
            return def;
        }
        try {
            double v = o.get(key).getAsDouble();
            return Double.isFinite(v) ? v : def;
        } catch (NumberFormatException e) {
            return def;
        }
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("texture", texture);
        o.addProperty("x", x);
        o.addProperty("y", y);
        o.addProperty("w", w);
        o.addProperty("h", h);
        return o;
    }

    /** Whether the text can be a texture path: {@code namespace:path.png} in the characters the game allows. */
    public static boolean validTexture(String s) {
        return s != null && s.matches("[a-z0-9_.-]+:[a-z0-9_./-]+\\.png");
    }
}
