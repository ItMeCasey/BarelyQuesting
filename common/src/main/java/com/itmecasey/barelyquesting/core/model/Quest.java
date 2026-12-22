package com.itmecasey.barelyquesting.core.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.itmecasey.barelyquesting.core.Json;

import java.util.ArrayList;
import java.util.List;

/** One quest: where it sits on the graph, what it needs (dependencies, locks, tasks) and what it gives (rewards). */
public final class Quest {
    public static final String SHOW_ALWAYS = "always";
    /** Once a quest before it is unlocked. */
    public static final String SHOW_NEAR = "near";
    /** Once its dependencies are done. */
    public static final String SHOW_READY = "ready";
    /** Only after it was completed. */
    public static final String SHOW_DONE = "done";
    public static final List<String> VISIBILITY = List.of(SHOW_ALWAYS, SHOW_NEAR, SHOW_READY, SHOW_DONE);

    public String id;
    public String title = "New Quest";
    /** Rich text, see {@code ui.RichText}. */
    public String description = "";
    public ItemSpec icon = ItemSpec.of("minecraft:book");
    /** Position on the graph grid, in cells (each cell is one node slot). */
    public int x;
    public int y;
    public final List<String> dependencies = new ArrayList<>();
    public final List<Def> tasks = new ArrayList<>();
    public final List<Def> rewards = new ArrayList<>();
    public final List<Def> locks = new ArrayList<>();
    /** Optional quests never block a chapter from counting as done. */
    public boolean optional;
    /** When the quest shows: {@link #SHOW_ALWAYS}, {@link #SHOW_NEAR}, {@link #SHOW_READY} or {@link #SHOW_DONE}. */
    public String visibility = SHOW_ALWAYS;
    /** Leaves out the lines leading to this quest. */
    public boolean hideLines;
    /** Keeps the description, tasks and rewards back until the quest is unlocked. */
    public boolean hideDetails;
    /** How many of the dependencies are enough; 0 needs all of them. */
    public int minDependencies;
    /** A dependency counts as soon as it is started. */
    public boolean dependenciesStarted;
    /** How many of the quests that depend on this one may be completed before the others close; 0 is no limit. */
    public int maxBranches;
    /** Starts over after its rewards are claimed and {@link #repeatAfter} seconds went by. */
    public boolean repeat;
    public long repeatAfter;
    /** Complete as soon as any one task is done, instead of all tasks. */
    public boolean anyTask;
    /** Color of the lines leading to this quest as {@code #RRGGBB}; empty uses the chapter's. */
    public String lineColor = "";
    /** Frame on the graph, see {@code ui.NodeShape}; empty is the chapter's. */
    public String shape = "";
    /** Size of the frame, 1 is the theme's own. */
    public double size = 1;

    public Quest(String id) {
        this.id = id;
    }

    public Def task(String taskId) {
        for (Def d : tasks) {
            if (d.id.equals(taskId)) {
                return d;
            }
        }
        return null;
    }

    public Def reward(String rewardId) {
        for (Def d : rewards) {
            if (d.id.equals(rewardId)) {
                return d;
            }
        }
        return null;
    }

    public static Quest fromJson(JsonObject o) {
        Quest q = new Quest(Json.str(o, "id", ""));
        q.title = Json.str(o, "title", q.title);
        q.description = Json.str(o, "description", "");
        if (o.has("icon")) {
            q.icon = ItemSpec.fromJson(o.get("icon"));
        }
        q.x = Json.integer(o, "x", 0);
        q.y = Json.integer(o, "y", 0);
        for (JsonElement e : Json.arr(o, "dependencies")) {
            q.dependencies.add(e.getAsString());
        }
        readDefs(Json.arr(o, "tasks"), q.tasks, "t");
        readDefs(Json.arr(o, "rewards"), q.rewards, "r");
        readDefs(Json.arr(o, "locks"), q.locks, "l");
        q.optional = Json.bool(o, "optional", false);
        // "hidden": true is how books before 2026.12.3 wrote "ready".
        q.visibility = Json.str(o, "visibility", Json.bool(o, "hidden", false) ? SHOW_READY : SHOW_ALWAYS);
        if (!VISIBILITY.contains(q.visibility)) {
            q.visibility = SHOW_ALWAYS;
        }
        q.hideLines = Json.bool(o, "hide_lines", false);
        q.hideDetails = Json.bool(o, "hide_details", false);
        q.minDependencies = Math.max(0, Json.integer(o, "min_dependencies", 0));
        q.dependenciesStarted = Json.bool(o, "dependencies_started", false);
        q.maxBranches = Math.max(0, Json.integer(o, "max_branches", 0));
        q.repeat = Json.bool(o, "repeat", false);
        q.repeatAfter = Math.max(0, Json.lng(o, "repeat_after", 0));
        q.anyTask = Json.bool(o, "any_task", false);
        q.lineColor = Json.str(o, "line_color", "");
        q.shape = Json.str(o, "shape", "");
        if (o.has("size") && o.get("size").isJsonPrimitive() && o.getAsJsonPrimitive("size").isNumber()) {
            q.size = Math.max(0.5, Math.min(4, o.get("size").getAsDouble()));
        }
        return q;
    }

    private static void readDefs(JsonArray array, List<Def> into, String prefix) {
        int n = 0;
        for (JsonElement e : array) {
            if (e.isJsonObject()) {
                Def d = Def.fromJson(e.getAsJsonObject());
                if (d.id.isEmpty()) {
                    d.id = prefix + n;
                }
                into.add(d);
                n++;
            }
        }
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("title", title);
        if (!description.isEmpty()) {
            o.addProperty("description", description);
        }
        o.add("icon", icon.toJson());
        o.addProperty("x", x);
        o.addProperty("y", y);
        if (!dependencies.isEmpty()) {
            JsonArray a = new JsonArray();
            dependencies.forEach(a::add);
            o.add("dependencies", a);
        }
        writeDefs(o, "tasks", tasks);
        writeDefs(o, "rewards", rewards);
        writeDefs(o, "locks", locks);
        if (optional) {
            o.addProperty("optional", true);
        }
        if (!visibility.equals(SHOW_ALWAYS)) {
            o.addProperty("visibility", visibility);
        }
        if (hideLines) {
            o.addProperty("hide_lines", true);
        }
        if (hideDetails) {
            o.addProperty("hide_details", true);
        }
        if (minDependencies > 0) {
            o.addProperty("min_dependencies", minDependencies);
        }
        if (dependenciesStarted) {
            o.addProperty("dependencies_started", true);
        }
        if (maxBranches > 0) {
            o.addProperty("max_branches", maxBranches);
        }
        if (repeat) {
            o.addProperty("repeat", true);
            if (repeatAfter > 0) {
                o.addProperty("repeat_after", repeatAfter);
            }
        }
        if (anyTask) {
            o.addProperty("any_task", true);
        }
        if (!lineColor.isEmpty()) {
            o.addProperty("line_color", lineColor);
        }
        if (!shape.isEmpty()) {
            o.addProperty("shape", shape);
        }
        if (size != 1) {
            o.addProperty("size", size);
        }
        return o;
    }

    private static void writeDefs(JsonObject o, String key, List<Def> defs) {
        if (defs.isEmpty()) {
            return;
        }
        JsonArray a = new JsonArray();
        for (Def d : defs) {
            a.add(d.toJson());
        }
        o.add(key, a);
    }

    public Quest copy() {
        return fromJson(toJson());
    }
}
