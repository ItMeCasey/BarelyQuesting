package com.itmecasey.barelyquesting.ui;

import com.itmecasey.barelyquesting.core.model.Def;
import com.itmecasey.barelyquesting.core.model.ItemSpec;
import com.itmecasey.barelyquesting.core.progress.Rewards;
import com.itmecasey.barelyquesting.core.task.TaskType;
import com.itmecasey.barelyquesting.core.task.TaskTypes;

import java.util.Locale;

/** Readable one-line texts for tasks and rewards, using the game's item names where the task names an item. */
public final class TaskText {
    private TaskText() {
    }

    /** {@code minecraft:the_nether} becomes {@code The Nether}. */
    public static String pretty(String id) {
        String s = id.contains(":") ? id.substring(id.indexOf(':') + 1) : id;
        StringBuilder sb = new StringBuilder();
        for (String part : s.replace('/', ' ').replace('_', ' ').split(" ")) {
            if (part.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(part.substring(0, 1).toUpperCase(Locale.ROOT)).append(part.substring(1));
        }
        return sb.toString();
    }

    private static String itemText(Gfx g, ItemSpec s) {
        String name = s.isTag() ? "any " + pretty(s.id()) : g.itemName(s.withCount(1));
        return (s.count() > 1 ? s.count() + "x " : "") + name;
    }

    /** The item a task asks for, or null when it is about something else. */
    public static ItemSpec icon(Def t) {
        if (!t.params.has("item")) {
            return null;
        }
        ItemSpec s = t.item("item");
        return s.isEmpty() && s.id().equals("minecraft:air") ? null : s;
    }

    public static String task(Gfx g, Def t) {
        TaskType type = TaskTypes.get(t.type);
        switch (t.type) {
            case "item":
                return Tr.t(t.bool("consume", false) ? "Submit %s" : "Have %s", itemText(g, t.item("item")));
            case "craft":
                return Tr.t("Craft %s", itemText(g, t.item("item")));
            case "obtain":
                return Tr.t("Obtain %s", itemText(g, t.item("item")));
            case "kill":
                return t.str("entity", "").isEmpty() ? Tr.t("Kill %s mobs", t.num("count", 1)) : Tr.t("Kill %s %s", t.num("count", 1), pretty(t.str("entity", "")));
            case "advancement":
                return Tr.t("Earn %s", pretty(t.str("advancement", "?")));
            case "dimension":
                return Tr.t("Visit %s", pretty(t.str("dimension", "?")));
            case "biome":
                return Tr.t("Visit the %s biome", pretty(t.str("biome", "?")));
            case "structure":
                return Tr.t("Find a %s", pretty(t.str("structure", "?")));
            case "fluid":
                return Tr.t("Deliver %s (mB)", pretty(t.str("fluid", "minecraft:water")));
            case "energy":
                return Tr.t("Deliver energy (FE)");
            case "statistic":
                return pretty(t.str("stat", "?")) + ": " + t.num("value", 1);
            default:
                return type == null ? t.type : Tr.text(Tr.server(type.describe(t)));
        }
    }

    public static String reward(Gfx g, Def r) {
        Rewards.RewardType type = Rewards.reward(r.type);
        String text = r.type.equals("item") ? itemText(g, r.item("item")) : type == null ? r.type : Tr.text(Tr.server(type.describe(r)));
        return QuestEngineScope.isTeam(r) ? Tr.t("%s (team)", text) : text;
    }

    /** Keeps the scope check in one place without the UI depending on the engine class. */
    private static final class QuestEngineScope {
        static boolean isTeam(Def r) {
            return r.str("scope", "player").equals("team");
        }
    }
}
