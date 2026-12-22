package com.itmecasey.barelyquesting.ui;

import com.itmecasey.barelyquesting.core.edit.EditOps;
import com.itmecasey.barelyquesting.core.model.Book;
import com.itmecasey.barelyquesting.core.model.Def;
import com.itmecasey.barelyquesting.core.model.ItemSpec;
import com.itmecasey.barelyquesting.core.model.Quest;
import com.itmecasey.barelyquesting.core.model.RewardPool;
import com.itmecasey.barelyquesting.core.progress.QuestEngine;
import com.itmecasey.barelyquesting.core.progress.Rewards;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The dialogs of reward pools: what is in one, the list of all pools and the editor of one. */
public final class PoolModals {
    private static final int ROW = 20;

    private PoolModals() {
    }

    static String describe(Def reward, RewardPool pool) {
        if (reward.type.equals(Rewards.CHOICE)) {
            return Tr.t("Choose: %s", Tr.text(pool.title));
        }
        long draws = reward.num("draws", 1);
        return draws > 1 ? Tr.t("%s random: %s", draws, Tr.text(pool.title)) : Tr.t("Random: %s", Tr.text(pool.title));
    }

    private static String chance(RewardPool pool, Def entry) {
        double total = pool.totalWeight();
        double percent = total <= 0 ? 0 : RewardPool.weight(entry) * 100 / total;
        return percent == 0 ? "0%" : percent < 1 ? "<1%" : Math.round(percent) + "%";
    }

    private static int entryIcon(Ui ui, Def e, int x, int y) {
        ui.slot(x, y, 18);
        if (e.type.equals("item")) {
            ItemSpec s = e.item("item");
            ui.g.item(s, x + 1, y + 1, 16);
        } else if (e.type.equals("xp")) {
            ui.g.item(ItemSpec.of("minecraft:experience_bottle", (int) Math.max(1, e.num("amount", 10))), x + 1, y + 1, 16);
        } else {
            ui.g.glyph("gift", x, y, 18, 18, ui.color("text_muted"));
        }
        return x + 22;
    }

    /** What a pool holds, as a small grid of slots. A click takes an entry when the reward is a choice the player may make now. */
    public static final class Contents extends Modals.Modal {
        private static final int CELL = 20;
        private static final int MOST_COLUMNS = 9;
        private static final int MOST_ROWS = 5;
        private final Quest quest;
        private final Def reward;
        private int scroll;

        public Contents(Quest quest, Def reward) {
            super(reward.type.equals(Rewards.CHOICE) ? Tr.t("Choose a reward") : Tr.t("Possible rewards"), 0, 0);
            this.quest = quest;
            this.reward = reward;
        }

        private int count(BookUi b) {
            RewardPool pool = b.st.book.pool(reward.str("pool", ""));
            return pool == null ? 0 : pool.entries.size();
        }

        private int rows(BookUi b) {
            return Math.max(1, (count(b) + MOST_COLUMNS - 1) / MOST_COLUMNS);
        }

        @Override
        int width(BookUi b, Gfx g) {
            int grid = Math.min(MOST_COLUMNS, Math.max(1, count(b))) * CELL - 2 + (rows(b) > MOST_ROWS ? 6 : 0);
            return Math.max(grid, g.textWidth(title, Gfx.BOLD) + 24) + 16;
        }

        @Override
        int height(BookUi b, Gfx g) {
            return Math.min(MOST_ROWS, rows(b)) * CELL + 32;
        }

        @Override
        void content(BookUi b, Ui ui, int x, int y, int w, int h) {
            RewardPool pool = b.st.book.pool(reward.str("pool", ""));
            if (pool == null) {
                return;
            }
            boolean choice = reward.type.equals(Rewards.CHOICE);
            boolean open = choice && b.st.status(quest) == QuestEngine.Status.COMPLETE && !b.st.isClaimed(quest, reward);
            int max = Math.max(0, rows(b) * CELL - h);
            scroll = Ui.clamp(scroll, 0, max);
            ui.clip(x, y, w, h);
            ui.zone(x, y, w, h, null, d -> scroll = Ui.clamp(scroll - (int) (d * CELL), 0, max));
            int columns = Math.min(MOST_COLUMNS, pool.entries.size());
            int left = x + (w - (max > 0 ? 6 : 0) - columns * CELL + 2) / 2;
            for (int i = 0; i < pool.entries.size(); i++) {
                Def e = pool.entries.get(i);
                int cx = left + i % MOST_COLUMNS * CELL;
                int cy = y - scroll + i / MOST_COLUMNS * CELL;
                String name = TaskText.reward(ui.g, e);
                boolean over = ui.hover(cx, cy, 18, 18);
                entryIcon(ui, e, cx, cy);
                if (over) {
                    ui.g.outline(cx, cy, 18, 18, ui.color("accent"));
                    if (!choice) {
                        ui.g.tooltip(java.util.List.of(name, chance(pool, e)), ui.mx, ui.my);
                    } else if (e.type.equals("item")) {
                        ui.g.itemTooltip(e.item("item"), ui.mx, ui.my);
                    } else {
                        ui.g.tooltip(java.util.List.of(name), ui.mx, ui.my);
                    }
                }
                if (open) {
                    ui.name(name, cx, cy, 18, 18);
                    ui.zone(cx, cy, 18, 18, bt -> {
                        b.closeModal();
                        b.st.choose(quest, reward, e);
                    }, null);
                }
            }
            ui.unclip();
            ui.scrollbar(x + w - 4, y, h, h, rows(b) * CELL, scroll);
        }
    }

    /** Every pool of the book. */
    public static final class Pools extends Modals.Modal {
        private int scroll;

        Pools() {
            super(Tr.t("Reward pools"), 240, 210);
            stays = true;
        }

        @Override
        void content(BookUi b, Ui ui, int x, int y, int w, int h) {
            List<RewardPool> pools = b.st.book.pools;
            int view = h - 20;
            int max = Math.max(0, pools.size() * ROW - view);
            scroll = Ui.clamp(scroll, 0, max);
            ui.clip(x, y, w, view);
            ui.zone(x, y, w, view, null, d -> scroll = Ui.clamp(scroll - (int) (d * ROW), 0, max));
            int cy = y - scroll;
            for (RewardPool p : new ArrayList<>(pools)) {
                ui.button(p.title + " (" + p.entries.size() + ")", x, cy, w - 26, ROW - 3, true, () -> b.open(new Edit(p.id)));
                ui.glyph(Tr.t("Delete %s", p.title), "trash", x + w - 23, cy, 17, ROW - 3, () -> b.st.edit(EditOps.removePool(p.id)));
                cy += ROW;
            }
            ui.unclip();
            ui.scrollbar(x + w - 4, y, view, view, pools.size() * ROW, scroll);
            ui.button(Tr.t("New pool"), x, y + h - 16, w, 16, true, () -> b.open(new Modals.Prompt(Tr.t("New reward pool"), "", false, name -> {
                if (name.isBlank()) {
                    return;
                }
                String base = Book.slug(name).isEmpty() ? "pool" : Book.slug(name);
                String id = base;
                for (int n = 2; b.st.book.pool(id) != null; n++) {
                    id = base + "_" + n;
                }
                RewardPool p = new RewardPool(id);
                p.title = name.trim();
                b.st.edit(EditOps.putPool(p, null));
                b.open(new Edit(id));
            })));
        }
    }

    /** One pool: its name, and every entry with its settings, weight and chance. */
    static final class Edit extends Modals.Modal {
        private final String id;
        private int scroll;
        private int contentH;

        Edit(String id) {
            super(Tr.t("Reward pool"), 270, 240);
            this.id = id;
            stays = true;
        }

        private void change(BookUi b, Consumer<RewardPool> change) {
            RewardPool p = b.st.book.pool(id);
            if (p == null) {
                return;
            }
            RewardPool copy = p.copy();
            change.accept(copy);
            if (!copy.toJson().equals(p.toJson())) {
                b.st.edit(EditOps.putPool(copy, null));
            }
        }

        @Override
        void content(BookUi b, Ui ui, int x, int y, int w, int h) {
            RewardPool p = b.st.book.pool(id);
            if (p == null) {
                return;
            }
            ui.g.text(ui.fit(p.title, w - 22, Gfx.BOLD), x, y + 3, ui.color("text"), Gfx.BOLD);
            ui.glyph(Tr.t("Rename"), "edit", x + w - 16, y, 16, 14, () -> b.open(new Modals.Prompt(Tr.t("Pool name"), p.title, false, name -> {
                if (!name.isBlank()) {
                    change(b, c -> c.title = name.trim());
                }
            })));
            int top = y + 18;
            int view = h - 38;
            ui.clip(x, top, w, view);
            ui.zone(x, top, w, view, null, d -> scroll = Ui.clamp(scroll - (int) (d * ROW), 0, Math.max(0, contentH - view)));
            int cy = top - scroll;
            for (int i = 0; i < p.entries.size(); i++) {
                final int at = i;
                Def e = p.entries.get(i);
                int tx = entryIcon(ui, e, x, cy);
                ui.g.text(ui.fit(TaskText.reward(ui.g, e), w - 48, 0), tx, cy + 5, ui.color("text"), 0);
                ui.glyph(Tr.t("Remove"), "cross", x + w - 20, cy + 2, 14, 14, () -> change(b, c -> c.entries.remove(at)));
                cy += ROW;
                for (Schemas.Param s : Schemas.poolEntry(e)) {
                    cy = QuestPanel.param(b, "", e, s, x + 22, cy, w - 30, set -> change(b, c -> set.accept(c.entries.get(at))));
                }
                ui.g.text(Tr.t("Weight"), x + 22, cy + 3, ui.color("text_muted"), 0);
                double weight = RewardPool.weight(e);
                String shown = weight == Math.rint(weight) ? String.valueOf((long) weight) : String.valueOf(weight);
                ui.button(shown, x + 22 + (w - 30) / 2 - 2, cy, 50, 14, true, () -> b.open(new Modals.Prompt(Tr.t("Weight"), shown, false, text -> {
                    try {
                        double v = Double.parseDouble(text.trim());
                        if (v >= 0 && v < 1e9) {
                            change(b, c -> c.entries.get(at).with("weight", v == Math.rint(v) ? (Number) (long) v : (Number) v));
                        }
                    } catch (NumberFormatException bad) {
                        b.say(Tr.t("Not a number: %s", text), true);
                    }
                })));
                String odds = chance(p, e);
                ui.g.text(odds, x + w - 10 - ui.g.textWidth(odds, 0), cy + 3, ui.color("text_muted"), 0);
                cy += 22;
            }
            contentH = cy + scroll - top;
            scroll = Ui.clamp(scroll, 0, Math.max(0, contentH - view));
            ui.unclip();
            ui.scrollbar(x + w - 4, top, view, view, contentH, scroll);
            ui.button(Tr.t("Add item"), x, y + h - 16, w / 2 - 2, 16, true, () -> b.open(new Modals.ItemPick(ItemSpec.of("minecraft:apple"), true,
                    spec -> change(b, c -> {
                        Def d = Def.of(freshId(c), "item");
                        d.params.add("item", spec.toJson());
                        c.entries.add(d);
                    }))));
            List<String> types = new ArrayList<>();
            for (Rewards.RewardType t : Rewards.rewards()) {
                if (!t.id().equals(Rewards.CHOICE) && !t.id().equals(Rewards.RANDOM)) {
                    types.add(t.id());
                }
            }
            ui.button(Tr.t("Add other"), x + w / 2 + 2, y + h - 16, w / 2 - 2, 16, true, () -> b.open(new Modals.ListPick(Tr.t("Add reward"), types, TaskText::pretty, false,
                    type -> change(b, c -> {
                        Def d = Def.of(freshId(c), type);
                        Schemas.applyDefaults(d, Schemas.poolEntry(d));
                        c.entries.add(d);
                    }))));
        }

        private static String freshId(RewardPool p) {
            int n = p.entries.size();
            while (p.entry("e" + n) != null) {
                n++;
            }
            return "e" + n;
        }
    }
}
