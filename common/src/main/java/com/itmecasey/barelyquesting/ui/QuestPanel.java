package com.itmecasey.barelyquesting.ui;

import com.itmecasey.barelyquesting.core.Durations;
import com.google.gson.JsonObject;
import com.itmecasey.barelyquesting.core.edit.EditOps;
import com.itmecasey.barelyquesting.core.model.Chapter;
import com.itmecasey.barelyquesting.core.model.Def;
import com.itmecasey.barelyquesting.core.model.ItemSpec;
import com.itmecasey.barelyquesting.core.model.Quest;
import com.itmecasey.barelyquesting.core.model.RewardPool;
import com.itmecasey.barelyquesting.core.progress.QuestEngine;
import com.itmecasey.barelyquesting.core.progress.QuestEngine.Status;
import com.itmecasey.barelyquesting.core.progress.Rewards;
import com.itmecasey.barelyquesting.core.task.TaskType;
import com.itmecasey.barelyquesting.core.task.TaskTypes;
import com.itmecasey.barelyquesting.theme.Theme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The right-hand panel: the selected quest for players, and its fields for editors. */
final class QuestPanel {
    private final BookUi book;
    private final Map<String, TextEditor> fields = new HashMap<>();
    private int scroll;
    private int contentH;
    private int px;
    private int py;
    private int pw;
    private int ph;
    private boolean previewing;

    QuestPanel(BookUi book) {
        this.book = book;
    }

    void reset() {
        scroll = 0;
        fields.clear();
    }

    boolean ownsFocusAt(int x, int y) {
        return false;
    }

    private String url;

    void render(int x, int y, int w, int h) {
        Quest q = book.selectedQuest();
        if (q == null) {
            return;
        }
        Ui ui = book.ui;
        Gfx g = ui.g;
        Theme th = ui.th;
        px = x;
        py = y;
        pw = w;
        ph = h;
        th.draw(g, "panel_inset", x, y, w, h);
        boolean edit = book.editing && !previewing;

        // title row
        g.item(q.icon, x + 5, y + 5, 16);
        g.text(ui.fit(Tr.text(q.title), w - 70, Gfx.BOLD), x + 25, y + 9, th.color("title"), Gfx.BOLD | Gfx.SHADOW);
        int bx = x + w - 15;
        ui.glyph(Tr.t("Close quest"), "cross", bx, y + 4, 12, 14, () -> book.select(""));
        bx -= 14;
        boolean pinned = book.st.pinned.contains(q.id);
        ui.glyph(pinned ? Tr.t("Unpin from the HUD") : Tr.t("Pin to the HUD"), "pin", bx, y + 4, 12, 14, true, pinned, () -> book.st.togglePin(q.id));
        if (book.editing) {
            bx -= 14;
            ui.glyph(previewing ? Tr.t("Back to editing") : Tr.t("Preview as a player"), previewing ? "edit" : "eye", bx, y + 4, 12, 14, () -> previewing = !previewing);
        }
        g.fill(x + 4, y + 23, w - 8, 1, th.color("panel_edge"));

        int vx = x + 3;
        int vy = y + 26;
        int vw = w - 6;
        int vh = h - 28;
        ui.clip(vx, vy, vw, vh);
        ui.zone(vx, vy, vw, vh, null, d -> scroll = Ui.clamp(scroll - (int) (d * 20), 0, Math.max(0, contentH - vh)));
        int cy = vy - scroll;
        url = null;
        if (edit) {
            cy = editor(q, vx + 2, cy, vw - 6);
        } else {
            cy = view(q, vx + 2, cy, vw - 6);
        }
        contentH = cy - (vy - scroll) + 6;
        ui.unclip();
        scroll = Ui.clamp(scroll, 0, Math.max(0, contentH - vh));
        ui.scrollbar(x + w - 5, vy, vh, vh, contentH, scroll);
    }

    // ================= player view =================

    private int view(Quest q, int x, int y, int w) {
        Ui ui = book.ui;
        Gfx g = ui.g;
        Theme th = ui.th;
        QuestEngine.Status s = book.st.status(q);
        String label = s == Status.COMPLETE ? Tr.t("Complete") : s == Status.CLAIMED ? Tr.t("Claimed") : s == Status.LOCKED ? Tr.t("Locked")
                : s == Status.IN_PROGRESS ? Tr.t("In progress") : Tr.t("Available");
        int color = s == Status.LOCKED ? th.color("danger") : s == Status.COMPLETE ? th.color("accent")
                : s == Status.CLAIMED ? th.color("success") : th.color("text_muted");
        g.text(label, x, y + 2, color, 0);
        if (book.editing || ClientEnv.Holder.get().advancedTooltips()) {
            int left = x + g.textWidth(label, 0) + 8;
            questId(q, left, y + 2, x + w - left);
        }
        y += 14;
        int times = book.st.engine().timesCompleted(book.st.teamId, q.id);
        if (q.repeat) {
            long wait = book.st.engine().repeatWait(book.st.teamId, q);
            String again = wait > 0 ? Tr.t("Again in %s", Durations.format((wait + 999) / 1000))
                    : q.repeatAfter > 0 ? Tr.t("Repeats after %s", Durations.format(q.repeatAfter)) : Tr.t("Repeats");
            g.text(ui.fit(times > 0 ? again + "  (done " + times + "x)" : again, w, 0), x, y, th.color("text_muted"), 0);
            y += 12;
        }
        boolean secret = book.st.detailsHidden(q);
        if (!q.description.isEmpty() && !secret) {
            List<List<RichText.Piece>> lines = RichText.layout(g, RichText.parse(Tr.text(q.description)), w);
            String[] hover = new String[1];
            y += RichText.draw(g, lines, x, y, th.color("text"), ui.mx, ui.my, hover);
            url = hover[0];
            if (url != null) {
                g.tooltip(List.of(url), ui.mx, ui.my);
                final String u = url;
                ui.zone(px, py, pw, ph, b -> g.setClipboard(u), null);
            }
            y += 6;
        }
        if (s == Status.LOCKED) {
            if (book.st.engine().branchClosed(book.st.teamId, q)) {
                g.text(ui.fit(Tr.t("Another branch was chosen"), w, 0), x, y, th.color("danger"), 0);
                y += 11;
            }
            if (q.minDependencies > 0 && q.minDependencies < q.dependencies.size()) {
                g.text(Tr.t("Needs any %s of:", q.minDependencies), x, y, th.color("text_muted"), 0);
                y += 11;
            }
            for (String dep : q.dependencies) {
                Quest d = book.st.book.quest(dep);
                if (d != null && !book.st.engine().dependencyMet(book.st.teamId, q, dep)) {
                    g.text(ui.fit(q.dependenciesStarted ? Tr.t("Start: %s", Tr.text(d.title)) : Tr.t("Needs: %s", Tr.text(d.title)), w, 0), x, y, th.color("danger"), 0);
                    y += 11;
                }
            }
            for (Def lock : q.locks) {
                Rewards.LockType lt = Rewards.lock(lock.type);
                g.text(ui.fit(lt == null ? lock.type : lt.describe(lock), w, 0), x, y, th.color("danger"), 0);
                y += 11;
            }
            y += 4;
        }
        if (secret) {
            return y;
        }
        y = heading(g, th, Tr.t("Tasks"), x, y, w);
        for (Def t : q.tasks) {
            y = taskRow(q, t, x, y, w, s);
        }
        if (!q.rewards.isEmpty()) {
            y += 4;
            y = heading(g, th, Tr.t("Rewards"), x, y, w);
            boolean anyLeft = false;
            for (Def r : q.rewards) {
                y = rewardRow(q, r, x, y, w, s);
                anyLeft |= !r.type.equals(Rewards.CHOICE) && !book.st.isClaimed(q, r);
            }
            if (s == Status.COMPLETE && anyLeft) {
                y += 2;
                ui.button(Tr.t("Claim rewards"), x, y, w, 16, true, () -> book.st.claim(q, null));
                y += 20;
            }
        }
        return y;
    }

    /** The quest's id at the right of a line; a click copies it. */
    private void questId(Quest q, int x, int y, int w) {
        Ui ui = book.ui;
        String text = ui.fit(q.id, w, 0);
        int tw = ui.g.textWidth(text, 0);
        int tx = x + w - tw;
        boolean over = ui.hover(tx, y - 1, tw, 10);
        ui.g.text(text, tx, y, ui.th.color(over ? "accent" : "text_muted"), 0);
        ui.zone(tx, y - 1, tw, 10, b -> {
            ui.g.setClipboard(q.id);
            book.say(Tr.t("Copied %s", q.id), false);
        }, null);
    }

    private int heading(Gfx g, Theme th, String text, int x, int y, int w) {
        g.text(text, x, y, th.color("accent"), Gfx.BOLD);
        g.fill(x, y + 10, w, 1, th.color("panel_edge"));
        return y + 14;
    }

    private int taskRow(Quest q, Def t, int x, int y, int w, Status s) {
        Ui ui = book.ui;
        Gfx g = ui.g;
        Theme th = ui.th;
        TaskType type = TaskTypes.get(t.type);
        long have = book.st.taskProgress(q, t);
        long need = QuestEngine.targetOf(t);
        boolean done = have >= need;
        ItemSpec icon = TaskText.icon(t);
        int tx = x;
        if (icon != null) {
            ui.slot(x, y, 18);
            g.item(icon, x + 1, y + 1, 16);
            itemClicks(icon, x, y, w - 16, 18);
            tx = x + 22;
        }
        ui.checkbox(x + w - 12, y + 2, 10, done, th.color("success"));
        String text = TaskText.task(g, t);
        g.text(ui.fit(text, w - (tx - x) - 16, 0), tx, y + 1, th.color(done ? "success" : "text"), 0);
        if (need > 1) {
            ui.bar(tx, y + 11, w - (tx - x) - 16, 10, (double) have / need);
            String n = have + "/" + need;
            g.text(n, tx + (w - (tx - x) - 16 - g.textWidth(n, 0)) / 2, y + 12, th.color("text"), Gfx.SHADOW);
        }
        int h = icon != null ? 22 : (need > 1 ? 21 : 13);
        boolean open = s != Status.LOCKED && !done;
        if (open && type != null && type.submits(t)) {
            ui.button(Tr.t("Submit items"), x + (tx - x), y + h, w - (tx - x) - 4, 14, true, () -> book.st.submit(q, t));
            h += 17;
        } else if (open && type != null && type.manual(t)) {
            ui.button(Tr.t("Check"), x + (tx - x), y + h, 60, 14, true, () -> book.st.check(q, t));
            h += 17;
        }
        return y + h + 3;
    }

    private int rewardRow(Quest q, Def r, int x, int y, int w, Status s) {
        Ui ui = book.ui;
        Gfx g = ui.g;
        Theme th = ui.th;
        Rewards.RewardType type = Rewards.reward(r.type);
        ItemSpec icon = r.type.equals("item") ? r.item("item") : null;
        boolean claimed = book.st.isClaimed(q, r);
        int tx = x;
        if (icon != null && !icon.isEmpty()) {
            ui.slot(x, y, 18);
            g.item(icon, x + 1, y + 1, 16);
            itemClicks(icon, x, y, w - 46, 18);
            tx = x + 22;
        }
        RewardPool pool = Rewards.pooled(r) ? book.st.book.pool(r.str("pool", "")) : null;
        String text = pool == null ? TaskText.reward(g, r) : PoolModals.describe(r, pool);
        if (pool != null) {
            ui.glyph(Tr.t("Show rewards"), r.type.equals(Rewards.CHOICE) ? "list" : "dist_random", x, y, 18, 18, () -> book.open(new PoolModals.Contents(q, r)));
            tx = x + 22;
        }
        g.text(ui.fit(text, w - (tx - x) - (s == Status.COMPLETE || claimed ? 48 : 4), 0), tx, y + 5, claimed ? th.color("text_muted") : th.color("text"), 0);
        int h = 20;
        if (s == Status.COMPLETE && !claimed) {
            boolean choice = r.type.equals(Rewards.CHOICE);
            ui.button(choice ? Tr.t("Choose") : Tr.t("Claim"), x + w - 44, y, 42, 16, true, () -> {
                if (choice) {
                    book.open(new PoolModals.Contents(q, r));
                } else {
                    book.st.claim(q, r);
                }
            });
        } else if (claimed) {
            g.text("claimed", x + w - 40, y + 5, th.color("success"), 0);
        }
        return y + h;
    }

    /** Left click: recipes, right click: uses, in the installed recipe viewer. */
    private void itemClicks(ItemSpec spec, int x, int y, int w, int h) {
        Ui ui = book.ui;
        ItemSpec single = spec.withCount(Math.max(1, spec.count()));
        if (ui.hover(x, y, w, h)) {
            if (spec.isTag()) {
                ui.g.tooltip(List.of("#" + spec.id()), ui.mx, ui.my);
            } else {
                ui.g.itemTooltip(single, ui.mx, ui.my);
            }
        }
        ui.zone(x, y, w, h, b -> {
            ClientEnv env = ClientEnv.Holder.get();
            boolean ok = b == 1 ? env.showUses(single) : env.showRecipes(single);
            if (!ok && !env.viewers().isEmpty()) {
                book.say(Tr.t("The recipe viewer has nothing for this item"), true);
            }
        }, null);
    }

    // ================= editor =================

    private void edit(Consumer<Quest> change) {
        Quest q = book.selectedQuest();
        Chapter c = q == null ? null : book.st.book.chapterOf(q.id);
        if (q == null || c == null) {
            return;
        }
        Quest copy = q.copy();
        change.accept(copy);
        if (!copy.toJson().equals(q.toJson())) {
            book.st.edit(EditOps.putQuest(c.id, copy, null));
        }
    }

    private TextEditor field(String key, String value, boolean multiline, int x, int y, int w, int h, Consumer<String> commit) {
        Ui ui = book.ui;
        Theme th = ui.th;
        String full = book.selected + "/" + key;
        TextEditor ed = fields.computeIfAbsent(full, k -> new TextEditor(multiline));
        ed.onCommit = commit;
        if (!ed.focused && !ed.text().equals(value)) {
            ed.set(value);
        }
        th.draw(ui.g, "slot", x, y, w, h);
        ed.draw(ui.g, x, y, w, h, th.color("text"), th.color("text_muted"), ui.now);
        ui.zone(x, y, w, h, b -> {
            book.setFocus(ed);
            ed.click(ui.g, ui.mx - x, ui.my - y);
        }, multiline ? d -> ed.scroll(-(int) Math.signum(d)) : null);
        return ed;
    }

    private int editor(Quest q, int x, int y, int w) {
        Ui ui = book.ui;
        Gfx g = ui.g;
        Theme th = ui.th;
        g.text(Tr.t("Title"), x, y, th.color("text_muted"), 0);
        questId(q, x + 40, y, w - 40);
        y += 10;
        field("title", q.title, false, x, y, w, 16, v -> edit(c -> c.title = v));
        y += 20;
        g.text(Tr.t("Description"), x, y, th.color("text_muted"), 0);
        y += 10;
        field("desc", q.description, true, x, y, w, 62, v -> edit(c -> c.description = v));
        y += 66;

        // icon and position
        ui.slot(x, y, 20);
        g.item(q.icon, x + 2, y + 2, 16);
        ui.zone(x, y, 20, 20, b -> book.open(new Modals.ItemPick(q.icon, false, spec -> edit(c -> c.icon = spec.withCount(1)))), null);
        if (ui.hover(x, y, 20, 20)) {
            g.tooltip(List.of(Tr.t("Icon")), ui.mx, ui.my);
        }
        int bx = x + 26;
        g.text("X", bx, y + 6, th.color("text_muted"), 0);
        ui.glyph(Tr.t("Move left"), "minus", bx + 8, y + 2, 12, 16, () -> edit(c -> c.x--));
        g.text(String.valueOf(q.x), bx + 23, y + 6, th.color("text"), 0);
        ui.glyph(Tr.t("Move right"), "plus", bx + 36, y + 2, 12, 16, () -> edit(c -> c.x++));
        bx += 56;
        g.text("Y", bx, y + 6, th.color("text_muted"), 0);
        ui.glyph(Tr.t("Move up"), "minus", bx + 8, y + 2, 12, 16, () -> edit(c -> c.y--));
        g.text(String.valueOf(q.y), bx + 23, y + 6, th.color("text"), 0);
        ui.glyph(Tr.t("Move down"), "plus", bx + 36, y + 2, 12, 16, () -> edit(c -> c.y++));
        y += 26;

        int third = (w - 4) / 3;
        ui.toggle(Tr.t("Optional"), x, y, third, 14, q.optional, () -> edit(c -> c.optional = !c.optional));
        ui.toggle(Tr.t("Any task"), x + third + 2, y, third, 14, q.anyTask, () -> edit(c -> c.anyTask = !c.anyTask));
        ui.toggle(Tr.t("Repeats"), x + 2 * (third + 2), y, third, 14, q.repeat, () -> edit(c -> c.repeat = !c.repeat));
        y += 18;
        if (q.repeat) {
            g.text(Tr.t("Repeat after"), x, y + 4, th.color("text_muted"), 0);
            field("repeat", q.repeatAfter == 0 ? "" : Durations.format(q.repeatAfter), false, x + w / 2, y, w - w / 2, 16, v -> {
                long seconds = Durations.parse(v);
                if (seconds < 0) {
                    book.say(Tr.t("Write a time like 1d 2h 30m"), true);
                } else {
                    edit(c -> c.repeatAfter = seconds);
                }
            });
            y += 20;
        }
        g.text(Tr.t("Shown"), x, y + 3, th.color("text_muted"), 0);
        ui.button(Tr.t(SHOWN.get(q.visibility)), x + third + 2, y, w - third - 2, 14, true, () -> edit(c -> c.visibility =
                Quest.VISIBILITY.get((Quest.VISIBILITY.indexOf(c.visibility) + 1) % Quest.VISIBILITY.size())));
        y += 16;
        int half = (w - 2) / 2;
        ui.toggle(Tr.t("Hide lines"), x, y, half, 14, q.hideLines, () -> edit(c -> c.hideLines = !c.hideLines));
        ui.toggle(Tr.t("Hide details"), x + half + 2, y, half, 14, q.hideDetails, () -> edit(c -> c.hideDetails = !c.hideDetails));
        y += 20;

        // dependencies
        y = heading(g, th, Tr.t("Needs"), x, y, w);
        for (int i = 0; i < q.dependencies.size(); i++) {
            final int idx = i;
            Quest d = book.st.book.quest(q.dependencies.get(i));
            g.text(ui.fit(d == null ? q.dependencies.get(i) : d.title, w - 18, 0), x + 2, y + 2, th.color("text"), 0);
            ui.glyph(Tr.t("Remove"), "cross", x + w - 14, y, 12, 14, () -> edit(c -> c.dependencies.remove(idx)));
            y += 15;
        }
        ui.button(Tr.t("+ Needs quest"), x, y, w, 14, true, () -> {
            List<String> ids = new ArrayList<>();
            for (Quest o : book.st.book.allQuests()) {
                if (!o.id.equals(q.id) && !q.dependencies.contains(o.id)) {
                    ids.add(o.id);
                }
            }
            book.open(new Modals.ListPick(Tr.t("Needs quest"), ids, id -> {
                Quest o = book.st.book.quest(id);
                return o == null ? id : o.title;
            }, false, id -> {
                if (book.st.book.reaches(id, q.id, new java.util.HashSet<>())) {
                    book.say(Tr.t("That would make a loop"), true);
                } else {
                    edit(c -> c.dependencies.add(id));
                }
            }));
        });
        y += 18;
        if (q.dependencies.size() > 1) {
            y = stepper(Tr.t("Enough"), q.minDependencies, q.dependencies.size() - 1, x, y, w, n -> edit(c -> c.minDependencies = n));
        }
        if (!q.dependencies.isEmpty()) {
            ui.toggle(Tr.t("Started is enough"), x, y, w, 14, q.dependenciesStarted, () -> edit(c -> c.dependenciesStarted = !c.dependenciesStarted));
            y += 16;
        }
        int branches = 0;
        for (Quest o : book.st.book.allQuests()) {
            branches += o.dependencies.contains(q.id) ? 1 : 0;
        }
        if (branches > 1) {
            y = stepper(Tr.t("Branches allowed"), q.maxBranches, branches - 1, x, y, w, n -> edit(c -> c.maxBranches = n));
        }
        y += 4;
        g.text(Tr.t("Shape"), x, y + 3, th.color("text_muted"), 0);
        for (int i = -1; i < NodeShape.ALL.size(); i++) {
            String shape = i < 0 ? "" : NodeShape.ALL.get(i);
            int sx = x + 34 + (i + 1) * 18;
            if (shapeButton(ui, shape, sx, y, q.shape.equals(shape), i < 0 ? Tr.t("Chapter's shape") : TaskText.pretty(shape))) {
                ui.zone(sx, y, 16, 16, b -> edit(c -> c.shape = shape), null);
            }
        }
        y += 20;
        g.text(Tr.t("Size"), x, y + 3, th.color("text_muted"), 0);
        ui.glyph(Tr.t("Smaller"), "minus", x + 34, y, 14, 14, q.size > 0.5, false, () -> edit(c -> c.size = Math.max(0.5, c.size - 0.25)));
        g.centeredText(Math.round(q.size * 100) + "%", x + 66, y + 3, th.color("text"), 0);
        ui.glyph(Tr.t("Larger"), "plus", x + 84, y, 14, 14, q.size < 4, false, () -> edit(c -> c.size = Math.min(4, c.size + 0.25)));
        y += 20;
        g.text(Tr.t("Line color"), x, y, th.color("text_muted"), 0);
        book.lineColors(q.lineColor, x, y + 10, hex -> edit(c -> c.lineColor = hex));
        y += 32;

        y = defs(Tr.t("Tasks"), "task", q, q.tasks, x, y, w);
        y = defs(Tr.t("Rewards"), "reward", q, q.rewards, x, y, w);
        y = defs(Tr.t("Locks"), "lock", q, q.locks, x, y, w);

        y += 4;
        ui.button(Tr.t("Delete quest"), x, y, w, 16, true, () -> book.open(new Modals.Confirm(Tr.t("Delete \"%s\"?", q.title),
                "", () -> {
                    book.st.edit(EditOps.removeQuest(q.id));
                    book.select("");
                })));
        y += 22;
        return y;
    }

    /** A small picture of a node shape in a slot; an empty name stands for the inherited one. */
    static boolean shapeButton(Ui ui, String shape, int x, int y, boolean on, String name) {
        ui.g.fill(x, y, 16, 16, ui.th.color(on ? "accent" : "panel_edge"));
        ui.g.fill(x + 1, y + 1, 14, 14, ui.th.color("slot"));
        if (shape.isEmpty()) {
            ui.g.line(x + 3, y + 13, x + 13, y + 3, 1.5, ui.th.color("danger"));
        } else {
            NodeShape.draw(ui.g, shape, x + 2, y + 2, 12, ui.th.color("node_available"), ui.th.color("text"));
        }
        if (ui.hover(x, y, 16, 16)) {
            ui.g.tooltip(List.of(name), ui.mx, ui.my);
        }
        return true;
    }

    private static final java.util.Map<String, String> SHOWN = java.util.Map.of(Quest.SHOW_ALWAYS, "Always", Quest.SHOW_NEAR, "When a quest before it opens",
            Quest.SHOW_READY, "When unlocked", Quest.SHOW_DONE, "When completed");

    /** A row with a number between two buttons; 0 reads "All". */
    private int stepper(String label, int value, int max, int x, int y, int w, java.util.function.IntConsumer set) {
        Ui ui = book.ui;
        ui.g.text(label, x, y + 3, ui.th.color("text_muted"), 0);
        int left = x + w - 62;
        ui.glyph(label + " -", "minus", left, y, 14, 14, value > 0, false, () -> set.accept(value - 1));
        ui.g.centeredText(value == 0 ? Tr.t("All") : String.valueOf(value), left + 31, y + 3, ui.th.color("text"), 0);
        ui.glyph(label + " +", "plus", left + 48, y, 14, 14, value < max, false, () -> set.accept(value + 1));
        return y + 16;
    }

    private List<Def> listOf(Quest q, String kind) {
        return kind.equals("task") ? q.tasks : kind.equals("reward") ? q.rewards : q.locks;
    }

    private List<Schemas.Param> schema(String kind, Def d) {
        List<Schemas.Param> p = kind.equals("task") ? Schemas.task(d.type) : kind.equals("reward") ? Schemas.reward(d.type) : Schemas.lock(d.type);
        return p.isEmpty() ? Schemas.generic(d.params) : p;
    }

    private List<String> typeIds(String kind) {
        List<String> ids = new ArrayList<>();
        if (kind.equals("task")) {
            for (TaskType t : TaskTypes.all()) {
                ids.add(t.id());
            }
        } else if (kind.equals("reward")) {
            for (Rewards.RewardType t : Rewards.rewards()) {
                ids.add(t.id());
            }
        } else {
            for (Rewards.LockType t : Rewards.locks()) {
                ids.add(t.id());
            }
        }
        return ids;
    }

    private int defs(String title, String kind, Quest q, List<Def> list, int x, int y, int w) {
        Ui ui = book.ui;
        Gfx g = ui.g;
        Theme th = ui.th;
        y += 4;
        y = heading(g, th, title, x, y, w);
        for (int i = 0; i < list.size(); i++) {
            final int idx = i;
            Def d = list.get(i);
            ui.button(d.type, x, y, w - 30, 14, true, () -> book.open(new Modals.ListPick(Tr.t("Change type"), typeIds(kind), s -> s, false, type -> edit(c -> {
                Def target = listOf(c, kind).get(idx);
                target.type = type;
                target.params = new JsonObject();
                Schemas.applyDefaults(target, schema(kind, target));
            }))));
            ui.glyph(Tr.t("Remove"), "cross", x + w - 14, y, 12, 14, () -> edit(c -> listOf(c, kind).remove(idx)));
            if (i > 0) {
                ui.glyph(Tr.t("Move up"), "arrow_up", x + w - 28, y, 12, 14, () -> edit(c -> java.util.Collections.swap(listOf(c, kind), idx, idx - 1)));
            }
            y += 16;
            for (Schemas.Param p : schema(kind, d)) {
                y = param(book, q.id, d, p, x + 4, y, w - 4, change -> edit(c -> change.accept(listOf(c, kind).get(idx))));
            }
            y += 3;
        }
        ui.button(kind.equals("task") ? Tr.t("+ Task") : kind.equals("reward") ? Tr.t("+ Reward") : Tr.t("+ Lock"), x, y, w, 14, true, () -> book.open(new Modals.ListPick(kind.equals("task") ? Tr.t("Add task") : kind.equals("reward") ? Tr.t("Add reward") : Tr.t("Add lock"), typeIds(kind), s -> s, false, type -> edit(c -> {
            Def d = Def.of(freshId(listOf(c, kind), kind.substring(0, 1)), type);
            Schemas.applyDefaults(d, schema(kind, d));
            listOf(c, kind).add(d);
        }))));
        return y + 18;
    }

    private static String freshId(List<Def> list, String prefix) {
        int n = list.size();
        while (true) {
            String id = prefix + n;
            boolean used = false;
            for (Def d : list) {
                used |= d.id.equals(id);
            }
            if (!used) {
                return id;
            }
            n++;
        }
    }

    /** One setting of a task, reward, lock or pool entry; {@code change} applies a change to it. */
    static int param(BookUi book, String questId, Def d, Schemas.Param p, int x, int y, int w, Consumer<Consumer<Def>> change) {
        Ui ui = book.ui;
        Gfx g = ui.g;
        Theme th = ui.th;
        String cur = p.kind == Schemas.Kind.ITEM ? d.item(p.key).toString() : d.params.has(p.key) && d.params.get(p.key).isJsonPrimitive()
                ? d.params.get(p.key).getAsString() : "";
        int lw = Math.min(w / 2 - 4, g.textWidth(p.label, 0) + 4);
        g.text(ui.fit(p.label, w / 2 - 6, 0), x, y + 3, th.color("text_muted"), 0);
        int vx = x + w / 2 - 2;
        int vw = w - w / 2 - 2;
        boolean over = ui.hover(vx, y, vw, 14);
        th.draw(g, over ? "button_hover" : "slot", vx, y, vw, 14);
        if (p.kind == Schemas.Kind.ITEM) {
            ItemSpec s = d.item(p.key);
            g.item(s, vx + 1, y - 1, 16);
            g.text(ui.fit(s.toString(), vw - 20, 0), vx + 18, y + 3, th.color("text"), 0);
        } else if (p.kind == Schemas.Kind.BOOL) {
            ui.checkbox(vx + 3, y + 2, 10, d.bool(p.key, false), th.color("success"));
        } else {
            if (p.kind == Schemas.Kind.POOL && book.st.book.pool(cur) != null) {
                cur = book.st.book.pool(cur).title;
            }
            g.text(ui.fit(cur.isEmpty() ? "-" : cur, vw - 6, 0), vx + 3, y + 3, th.color("text"), 0);
        }
        ui.zone(vx, y, vw, 14, b -> editParam(book, questId, d, p, change), null);
        return y + 16;
    }

    private static void editParam(BookUi book, String questId, Def d, Schemas.Param p, Consumer<Consumer<Def>> change) {
        switch (p.kind) {
            case BOOL:
                change.accept(t -> {
                    t.params.addProperty(p.key, !t.bool(p.key, false));
                });
                break;
            case CHOICE: {
                String[] opts = p.ref.split(",");
                String cur = d.str(p.key, p.def);
                int at = 0;
                for (int i = 0; i < opts.length; i++) {
                    if (opts[i].equals(cur)) {
                        at = i;
                    }
                }
                final String next = opts[(at + 1) % opts.length];
                change.accept(t -> t.params.addProperty(p.key, next));
                break;
            }
            case NUMBER:
                book.open(new Modals.Prompt(p.label, d.params.has(p.key) ? d.str(p.key, "") : p.def, true, text -> change.accept(t -> {
                    try {
                        t.params.addProperty(p.key, Long.parseLong(text.trim().split("\\.")[0]));
                    } catch (NumberFormatException e) {
                        t.params.remove(p.key);
                    }
                })));
                break;
            case ITEM:
                book.open(new Modals.ItemPick(d.item(p.key), true, spec -> change.accept(t -> t.params.add(p.key, spec.toJson()))));
                break;
            case REGISTRY:
                book.open(new Modals.ListPick(p.label, ClientEnv.Holder.get().ids(p.ref), s -> s, true,
                        v -> change.accept(t -> {
                            if (v.isEmpty()) {
                                t.params.remove(p.key);
                            } else {
                                t.params.addProperty(p.key, v);
                            }
                        })));
                break;
            case POOL: {
                List<String> pools = new ArrayList<>();
                book.st.book.pools.forEach(pool -> pools.add(pool.id));
                if (pools.isEmpty()) {
                    book.open(new PoolModals.Pools());
                    break;
                }
                book.open(new Modals.ListPick(p.label, pools, id -> book.st.book.pool(id) == null ? id : book.st.book.pool(id).title, false,
                        v -> change.accept(t -> t.params.addProperty(p.key, v))));
                break;
            }
            case QUEST: {
                List<String> ids = new ArrayList<>();
                for (Quest o : book.st.book.allQuests()) {
                    if (!o.id.equals(questId)) {
                        ids.add(o.id);
                    }
                }
                book.open(new Modals.ListPick(p.label, ids, id -> {
                    Quest o = book.st.book.quest(id);
                    return o == null ? id : o.title;
                }, false, v -> change.accept(t -> t.params.addProperty(p.key, v))));
                break;
            }
            default:
                book.open(new Modals.Prompt(p.label, d.str(p.key, ""), false, text -> change.accept(t -> {
                    if (text.isEmpty()) {
                        t.params.remove(p.key);
                    } else {
                        t.params.addProperty(p.key, text);
                    }
                })));
        }
    }
}
