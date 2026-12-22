package com.itmecasey.barelyquesting.core.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.itmecasey.barelyquesting.core.Json;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/** A named set of rewards that {@code choice} and {@code random} rewards draw from. Each entry is a reward with a {@code weight}. */
public final class RewardPool {
    public String id;
    public String title = "Reward pool";
    /** The entries' own settings, {@code weight} among them (1 when left out, 0 is never drawn at random). */
    public final List<Def> entries = new ArrayList<>();

    public RewardPool(String id) {
        this.id = id;
    }

    public static double weight(Def entry) {
        JsonElement w = entry.params.get("weight");
        return w == null || !w.isJsonPrimitive() || !w.getAsJsonPrimitive().isNumber() ? 1 : Math.max(0, w.getAsDouble());
    }

    public double totalWeight() {
        double total = 0;
        for (Def e : entries) {
            total += weight(e);
        }
        return total;
    }

    public Def entry(String entryId) {
        for (Def e : entries) {
            if (e.id.equals(entryId)) {
                return e;
            }
        }
        return null;
    }

    /** One entry at random by weight; null when nothing can be drawn. */
    public Def draw(RandomGenerator random) {
        double left = random.nextDouble() * totalWeight();
        Def last = null;
        for (Def e : entries) {
            double w = weight(e);
            if (w > 0) {
                last = e;
                left -= w;
                if (left < 0) {
                    return e;
                }
            }
        }
        return last;
    }

    public static RewardPool fromJson(JsonObject o) {
        RewardPool p = new RewardPool(Json.str(o, "id", ""));
        p.title = Json.str(o, "title", p.title);
        int n = 0;
        for (JsonElement e : Json.arr(o, "entries")) {
            if (e.isJsonObject()) {
                Def d = Def.fromJson(e.getAsJsonObject());
                if (d.id.isEmpty() || p.entry(d.id) != null) {
                    d.id = "e" + n;
                }
                p.entries.add(d);
            }
            n++;
        }
        return p;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("id", id);
        o.addProperty("title", title);
        JsonArray a = new JsonArray();
        entries.forEach(e -> a.add(e.toJson()));
        o.add("entries", a);
        return o;
    }

    public RewardPool copy() {
        return fromJson(toJson());
    }
}
