package com.itmecasey.barelyquesting.core.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.itmecasey.barelyquesting.core.Json;

import java.util.ArrayList;
import java.util.List;

/** A chapter: a titled group of quests drawn on one graph. */
public final class Chapter {
    public String id;
    public String title = "New Chapter";
    public ItemSpec icon = ItemSpec.of("minecraft:book");
    /** Chapters with the same group name are listed together. */
    public String group = "";
    /** Texture behind this chapter's graph ({@code namespace:path.png}), stretched to the graph area; empty for the theme's panel. */
    public String background = "";
    /** How dependency lines run: square, straight or curved. Empty is square. */
    public String lines = "";
    /** Color of the dependency lines as {@code #RRGGBB}; empty uses the theme. A quest can have its own. */
    public String lineColor = "";
    /** Frame of the quests that do not set their own; empty is the theme's. */
    public String shape = "";
    /** Pictures on the graph, drawn in this order. */
    public final List<Picture> images = new ArrayList<>();
    public final List<Quest> quests = new ArrayList<>();

    public Chapter(String id) {
        this.id = id;
    }

    /** Everything but the quests, for an edit that changes the chapter itself. */
    public Chapter headerCopy() {
        return fromJson(headerJson());
    }

    public Quest quest(String questId) {
        for (Quest q : quests) {
            if (q.id.equals(questId)) {
                return q;
            }
        }
        return null;
    }

    public static Chapter fromJson(JsonObject o) {
        Chapter c = new Chapter(Json.str(o, "id", ""));
        c.title = Json.str(o, "title", c.title);
        if (o.has("icon")) {
            c.icon = ItemSpec.fromJson(o.get("icon"));
        }
        c.group = Json.str(o, "group", "");
        c.background = Json.str(o, "background", "");
        c.lines = Json.str(o, "lines", "");
        c.lineColor = Json.str(o, "line_color", "");
        c.shape = Json.str(o, "shape", "");
        for (JsonElement e : Json.arr(o, "images")) {
            if (e.isJsonObject()) {
                c.images.add(Picture.fromJson(e.getAsJsonObject()));
            }
        }
        for (JsonElement e : Json.arr(o, "quests")) {
            if (e.isJsonObject()) {
                c.quests.add(Quest.fromJson(e.getAsJsonObject()));
            }
        }
        return c;
    }

    /** The chapter without its quests (used by edit operations and the book file). */
    public JsonObject headerJson() {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("title", title);
        o.add("icon", icon.toJson());
        if (!group.isEmpty()) {
            o.addProperty("group", group);
        }
        if (!background.isEmpty()) {
            o.addProperty("background", background);
        }
        if (!lines.isEmpty()) {
            o.addProperty("lines", lines);
        }
        if (!lineColor.isEmpty()) {
            o.addProperty("line_color", lineColor);
        }
        if (!shape.isEmpty()) {
            o.addProperty("shape", shape);
        }
        if (!images.isEmpty()) {
            JsonArray a = new JsonArray();
            for (Picture p : images) {
                a.add(p.toJson());
            }
            o.add("images", a);
        }
        return o;
    }

    public JsonObject toJson() {
        JsonObject o = headerJson();
        JsonArray a = new JsonArray();
        for (Quest q : quests) {
            a.add(q.toJson());
        }
        o.add("quests", a);
        return o;
    }
}
