package com.itmecasey.barelyquesting.ui;

import com.itmecasey.barelyquesting.core.edit.EditOps;
import com.itmecasey.barelyquesting.core.model.Chapter;
import com.itmecasey.barelyquesting.core.model.ItemSpec;
import com.itmecasey.barelyquesting.core.model.Quest;
import com.itmecasey.barelyquesting.core.progress.QuestEngine.Status;
import com.itmecasey.barelyquesting.theme.Theme;
import com.itmecasey.barelyquesting.theme.ThemeManager;
import java.util.List;

/**
 * The quest book screen, with no Minecraft types. A version module's {@code QuestScreen} forwards render and input here.
 * Layout: header (title and buttons), chapter list on the left, the graph or list in the middle, the selected quest on the right.
 */
public final class BookUi {
    public static final int HEADER = 24;
    public static final int SIDEBAR = 124;

    final ClientState st = ClientState.get();
    final Ui ui = new Ui();
    final GraphView graph = new GraphView(this);
    final ListView list = new ListView(this);
    final QuestPanel panel = new QuestPanel(this);

    public String chapterId = "";
    public String selected = "";
    public boolean editing;
    Modals.Modal modal;
    TextEditor focus;
    int sidebarScroll;
    String linkFrom;
    String pendingSelect;
    /** The book steps aside while the player drags the tracker to its place. */
    private boolean placingHud;
    private boolean hudDrag;
    private int hudGrabX;
    private int hudGrabY;

    int bx;
    int by;
    int bw;
    int bh;
    int mainX;
    int mainY;
    int mainW;
    int mainH;
    int panelX;
    int panelW;

    public BookUi() {
        chapterId = st.lastChapter;
    }

    public ClientState state() {
        return st;
    }

    /** Presses a button of the last frame by its label (dev tour and tests). */
    public boolean press(String label) {
        return ui.press(label);
    }

    public Ui ui() {
        return ui;
    }

    public Chapter chapter() {
        Chapter c = st.book.chapter(chapterId);
        if (c == null && !st.book.chapters.isEmpty()) {
            c = st.book.chapters.get(0);
            chapterId = c.id;
        }
        return c;
    }

    public Quest selectedQuest() {
        return selected.isEmpty() ? null : st.book.quest(selected);
    }

    public void select(String questId) {
        if (!questId.equals(selected)) {
            panel.reset();
        }
        selected = questId;
        Chapter c = st.book.chapterOf(questId);
        if (c != null) {
            chapterId = c.id;
            st.lastChapter = c.id;
        }
    }

    public void openOn(String questId) {
        if (questId != null && !questId.isEmpty() && st.book.quest(questId) != null) {
            select(questId);
            graph.centerOn(st.book.quest(questId));
        }
    }

    /** Quests picked together in the editor, to move, copy or delete at once. */
    public final java.util.Set<String> marked = new java.util.LinkedHashSet<>();

    public void open(Modals.Modal m) {
        m.parent = modal != null && modal.stays ? modal : null;
        modal = m;
        setFocus(null);
    }

    public void closeModal() {
        modal = modal == null ? null : modal.parent;
    }

    public boolean hasModal() {
        return modal != null;
    }

    void setFocus(TextEditor e) {
        if (focus != null && focus != e) {
            focus.blur();
        }
        focus = e;
        if (e != null) {
            e.focus();
        }
    }

    public boolean typing() {
        return focus != null && focus.focused;
    }

    /** Sends a themed message to the status line. */
    void say(String text, boolean error) {
        st.note = text;
        st.messageIsError = error;
        st.messageAt = ClientEnv.Holder.get().millis();
    }

    // ---- drawing ----

    public void render(Gfx g, int mouseX, int mouseY) {
        Theme th = ThemeManager.current();
        long now = ClientEnv.Holder.get().millis();
        ui.begin(g, th, mouseX, mouseY, now);
        if (st.pendingSound != null) {
            g.sound(st.pendingSound, 1.0f);
            st.pendingSound = null;
        }
        if (editing && !st.canEdit) {
            editing = false;
        }
        int sw = g.width();
        int sh = g.height();
        if (placingHud) {
            placeHud(g, th);
            ui.end();
            return;
        }
        bx = st.fullscreen ? 0 : Math.max(6, sw / 40);
        by = st.fullscreen ? 0 : Math.max(6, sh / 30);
        bw = sw - bx * 2;
        bh = sh - by * 2;
        g.fill(0, 0, sw, sh, th.color("background"));
        th.draw(g, "panel", bx, by, bw, bh);
        if (pendingSelect != null && st.book.quest(pendingSelect) != null) {
            select(pendingSelect);
            pendingSelect = null;
        }
        Chapter chapter = chapter();
        boolean showPanel = selectedQuest() != null;
        panelW = showPanel ? Math.min(230, Math.max(150, bw * 2 / 5)) : 0;
        mainX = bx + SIDEBAR;
        mainY = by + HEADER;
        mainW = bw - SIDEBAR - panelW;
        mainH = bh - HEADER;
        panelX = mainX + mainW;

        header(g, th);
        sidebar(g, th);
        if (chapter == null) {
            g.centeredText(Tr.t("No chapters"), mainX + mainW / 2, mainY + 40, th.color("text_muted"), 0);
        } else {
            int top = mainY;
            if (editing) {
                toolbar(g, th, mainX + 2, top + 2, mainW - 4);
                top += 22;
            }
            int h = mainY + mainH - top - 2;
            if (st.view.equals("list")) {
                list.render(chapter, mainX + 2, top, mainW - 4, h);
            } else {
                graph.render(chapter, mainX + 2, top, mainW - 4, h);
            }
        }
        if (showPanel) {
            panel.render(panelX, mainY, panelW - 3, mainH - 3);
        }
        statusLine(g, th);
        if (modal != null) {
            ui.clearZones();
            g.raise();
            g.fill(0, 0, sw, sh, 0x90000000);
            modal.render(this, ui);
        }
        g.raise();
        Hud.renderToasts(ui);
        ui.end();
    }

    private void placeHud(Gfx g, Theme th) {
        int sw = g.width();
        g.fill(0, 0, sw, g.height(), 0x40000000);
        boolean drawn = Hud.renderTracker(g, st, th);
        int[] box = Hud.box(g, st);
        if (!drawn) {
            g.fill(box[0], box[1], box[2], box[3], 0x90000000);
            g.centeredText(Tr.t("Tracker"), box[0] + box[2] / 2, box[1] + box[3] / 2 - 4, th.color("title"), Gfx.SHADOW);
        }
        g.outline(box[0] - 1, box[1] - 1, box[2] + 2, box[3] + 2, th.color("accent"));
        ui.zone(box[0], box[1], box[2], box[3], b -> {
            hudDrag = true;
            hudGrabX = ui.mx - box[0];
            hudGrabY = ui.my - box[1];
        }, null);
        int y = g.height() / 2 - 8;
        ui.button(Tr.t("Reset"), sw / 2 - 52, y, 50, 16, true, () -> {
            st.hudX = 0;
            st.hudY = 0;
        });
        ui.button(Tr.t("Done"), sw / 2 + 2, y, 50, 16, true, this::donePlacingHud);
    }

    private void donePlacingHud() {
        placingHud = false;
        hudDrag = false;
        st.saveSettings();
    }

    private void header(Gfx g, Theme th) {
        th.draw(g, "header", bx + 2, by + 2, bw - 4, HEADER - 4);
        g.text(ui.fit(Tr.text(st.book.title), 160, Gfx.BOLD), bx + 8, by + 8, th.color("title"), Gfx.BOLD | Gfx.SHADOW);
        int x = bx + bw - 6;
        int y = by + 4;
        int h = HEADER - 8;
        int step = h + 3;
        x -= h;
        ui.glyph(Tr.t("Close"), "cross", x, y, h, h, () -> closeRequested = true);
        x -= step;
        ui.glyph(st.fullscreen ? Tr.t("Exit full screen") : Tr.t("Full screen"), "expand", x, y, h, h, true, st.fullscreen, () -> {
            st.fullscreen = !st.fullscreen;
            st.saveSettings();
        });
        x -= step;
        ui.glyph(Tr.t("Themes"), "palette", x, y, h, h, () -> open(new Modals.ThemePick()));
        x -= step;
        ui.glyph(Tr.t("Team"), "team", x, y, h, h, () -> open(new Modals.TeamPanel()));
        Chapter curChapter = chapter();
        if (curChapter != null) {
            boolean isTracked = curChapter.id.equals(st.trackedChapter);
            x -= step;
            ui.glyph(Tr.t("Track chapter"), "pin", x, y, h, h, true, isTracked, () -> {
                st.trackedChapter = isTracked ? "" : curChapter.id;
                st.saveSettings();
            });
        }
        x -= step;
        ui.glyph(Tr.t("Place HUD"), "hud", x, y, h, h, () -> placingHud = true);
        if (hasAnyClaimable()) {
            x -= step;
            ui.glyph(Tr.t("Claim all"), "gift", x, y, h, h, st::claimAll);
        }
        if (st.canEdit) {
            x -= step;
            ui.glyph(Tr.t("Edit"), "edit", x, y, h, h, true, editing, () -> {
                editing = !editing;
                marked.clear();
                linkFrom = null;
            });
        }
        x -= step + 6;
        ui.glyph(Tr.t("List"), "list", x, y, h, h, true, st.view.equals("list"), () -> {
            st.view = "list";
            st.saveSettings();
        });
        x -= step;
        ui.glyph(Tr.t("Graph"), "graph", x, y, h, h, true, !st.view.equals("list"), () -> {
            st.view = "graph";
            st.saveSettings();
        });
    }

    boolean closeRequested;

    public boolean consumeCloseRequest() {
        boolean c = closeRequested;
        closeRequested = false;
        return c;
    }

    private boolean hasAnyClaimable() {
        for (Quest q : st.book.allQuests()) {
            if (st.status(q) == Status.COMPLETE) {
                for (com.itmecasey.barelyquesting.core.model.Def r : q.rewards) {
                    if (!r.type.equals("choice") && !st.isClaimed(q, r)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private void sidebar(Gfx g, Theme th) {
        int x = bx + 3;
        int y = mainY;
        int w = SIDEBAR - 4;
        int h = mainH - 3 - (editing ? 24 : 0);
        th.draw(g, "panel_inset", x, y, w, mainH - 3);
        ui.clip(x + 1, y + 1, w - 2, h - 2);
        int rowH = 24;
        int cy = y + 2 - sidebarScroll;
        for (Chapter c : st.book.chapters) {
            boolean sel = c.id.equals(chapterId);
            int done = 0;
            int total = 0;
            boolean claimable = false;
            for (Quest q : c.quests) {
                if (!st.isVisible(q)) {
                    continue;
                }
                total++;
                Status s = st.status(q);
                if (s == Status.COMPLETE || s == Status.CLAIMED) {
                    done++;
                }
                if (s == Status.COMPLETE) {
                    for (com.itmecasey.barelyquesting.core.model.Def r : q.rewards) {
                        if (!st.isClaimed(q, r)) {
                            claimable = true;
                            break;
                        }
                    }
                }
            }
            th.draw(g, sel ? "tab_selected" : (ui.hover(x + 2, cy, w - 4, rowH - 2) ? "button_hover" : "tab"), x + 2, cy, w - 4, rowH - 2);
            g.item(c.icon, x + 5, cy + 3, 16);
            g.text(ui.fit(Tr.text(c.title), w - (claimable ? 40 : 30), 0), x + 24, cy + 3, th.color(sel ? "title" : "text"), 0);
            String count = done + "/" + total;
            g.text(count, x + 24, cy + 12, done == total && total > 0 ? th.color("success") : th.color("text_muted"), 0);
            if (claimable) {
                int pulse = (ui.now / 400) % 2 == 0 ? th.color("accent") : th.color("title");
                g.glyph("gift", x + w - 17, cy + 1, 14, 14, pulse);
            }
            final String id = c.id;
            ui.zone(x + 2, cy, w - 4, rowH - 2, b -> {
                g.sound(th.sound("click"), 1.0f);
                if (id.equals(chapterId) && editing && b == 0) {
                    open(new Modals.ChapterEdit(id));
                    return;
                }
                chapterId = id;
                st.lastChapter = id;
                selected = "";
                panel.reset();
                graph.centerOn(null);
                st.saveSettings();
            }, d -> sidebarScroll = Math.max(0, sidebarScroll - (int) (d * 12)));
            cy += rowH;
        }
        ui.unclip();
        if (editing) {
            ui.button(Tr.t("+ Chapter"), x + 2, y + mainH - 3 - 22, w - 4, 20, true, () -> open(new Modals.Prompt(Tr.t("New chapter"), "", false, name -> {
                if (name.isBlank()) {
                    return;
                }
                Chapter c = new Chapter(st.book.newChapterId(name));
                c.title = name.trim();
                c.icon = ItemSpec.of("minecraft:book");
                st.edit(EditOps.putChapter(c, null));
                chapterId = c.id;
            })));
        }
    }

    private void toolbar(Gfx g, Theme th, int x, int y, int w) {
        int h = 18;
        int step = h + 3;
        ui.glyph(Tr.t("Add quest"), "plus", x, y, h, h, chapter() != null, false, () -> graph.addQuestAtCenter());
        x += step;
        ui.glyph(Tr.t("Add image"), "image", x, y, h, h, chapter() != null, false, () -> graph.addImageAtCenter());
        x += step;
        ui.glyph(linkFrom == null ? Tr.t("Link") : Tr.t("Linking..."), "link", x, y, h, h, true, linkFrom != null, () -> {
            if (linkFrom != null) {
                linkFrom = null;
            } else if (!selected.isEmpty()) {
                linkFrom = selected;
            } else {
                say(Tr.t("No quest selected"), true);
            }
        });
        x += step + 6;
        boolean any = !graph.picked().isEmpty();
        ui.glyph(Tr.t("Copy"), "action_copy", x, y, h, h, any, false, () -> graph.copy(g));
        x += step;
        ui.glyph(Tr.t("Paste"), "paste", x, y, h, h, chapter() != null, false, () -> graph.paste(g));
        x += step;
        ui.glyph(Tr.t("Delete"), "trash", x, y, h, h, any, false, graph::deletePicked);
        x += step + 6;
        ui.glyph(Tr.t("Reward pools"), "dist_random", x, y, h, h, () -> open(new PoolModals.Pools()));
        x += step + 6;
        ui.glyph(Tr.t("Undo"), "undo", x, y, h, h, st.canUndo(), false, st::undo);
        x += step;
        ui.glyph(Tr.t("Redo"), "redo", x, y, h, h, st.canRedo(), false, st::redo);
    }

    private void statusLine(Gfx g, Theme th) {
        long age = ClientEnv.Holder.get().millis() - st.messageAt;
        if (st.note.isEmpty() || age > 6000) {
            return;
        }
        int w = Math.min(bw - 20, g.textWidth(st.note, 0) + 12);
        int x = bx + (bw - w) / 2;
        int y = by + bh - 20;
        g.fill(x, y, w, 15, 0xE0000000);
        g.outline(x, y, w, 15, st.messageIsError ? th.color("danger") : th.color("panel_edge"));
        g.text(ui.fit(st.note, w - 8, 0), x + 5, y + 4, st.messageIsError ? th.color("danger") : th.color("text"), 0);
    }

    // ---- input ----

    /** A click with the {@link Keys} modifier bits that were held. */
    public boolean mouseClicked(int x, int y, int button, int mods) {
        ui.shift = (mods & Keys.MOD_SHIFT) != 0;
        try {
            return mouseClicked(x, y, button);
        } finally {
            ui.shift = false;
        }
    }

    public boolean mouseClicked(int x, int y, int button) {
        ui.mx = x;
        ui.my = y;
        if (modal == null && focus != null) {
            // A click outside the focused field commits it; the click itself still goes to whatever was hit.
            if (!panel.ownsFocusAt(x, y)) {
                setFocus(null);
            }
        }
        return ui.click(x, y, button);
    }

    public boolean mouseDragged(int x, int y, int button) {
        ui.mx = x;
        ui.my = y;
        if (placingHud) {
            if (hudDrag && ui.g != null) {
                Hud.moveTo(ui.g, st, x - hudGrabX, y - hudGrabY);
            }
            return hudDrag;
        }
        if (modal != null) {
            return false;
        }
        return graph.dragged(x, y);
    }

    public boolean mouseReleased(int x, int y, int button) {
        if (placingHud) {
            boolean was = hudDrag;
            hudDrag = false;
            return was;
        }
        return graph.released(x, y);
    }

    public boolean mouseScrolled(int x, int y, double amount) {
        ui.mx = x;
        ui.my = y;
        return ui.scroll(x, y, amount);
    }

    /** Returns true if the key was used. Escape closes layers one at a time. */
    public boolean keyPressed(Gfx g, int key, int mods) {
        if (placingHud) {
            if (key == Keys.ESCAPE) {
                donePlacingHud();
            }
            return true;
        }
        if (modal != null) {
            if (modal.key(this, g, key, mods)) {
                return true;
            }
            if (key == Keys.ESCAPE) {
                closeModal();
                return true;
            }
            return true;
        }
        if (focus != null && focus.focused) {
            return focus.keyPressed(key, mods, g);
        }
        boolean ctrl = (mods & Keys.MOD_CTRL) != 0;
        if (editing && ctrl && key == Keys.Z) {
            st.undo();
            return true;
        }
        if (editing && ctrl && key == Keys.Y) {
            st.redo();
            return true;
        }
        if (editing && ctrl && key == Keys.C) {
            graph.copy(g);
            return true;
        }
        if (editing && ctrl && key == Keys.V) {
            graph.paste(g);
            return true;
        }
        if (editing && ctrl && key == Keys.A && chapter() != null) {
            chapter().quests.forEach(q -> marked.add(q.id));
            return true;
        }
        if (editing && key == Keys.DELETE) {
            graph.deletePicked();
            return true;
        }
        if (key == Keys.ESCAPE) {
            if (!marked.isEmpty()) {
                marked.clear();
                return true;
            }
            if (linkFrom != null) {
                linkFrom = null;
                return true;
            }
            if (!selected.isEmpty()) {
                selected = "";
                panel.reset();
                return true;
            }
            return false;
        }
        return false;
    }

    public boolean charTyped(char c) {
        if (modal != null) {
            return modal.chr(c);
        }
        return focus != null && focus.charTyped(c);
    }

    /** Called when the screen closes. */
    public void closed() {
        setFocus(null);
        st.saveSettings();
    }

    private static final List<String> LINE_COLORS = List.of("#E05252", "#F2843D", "#F2C53D", "#6FC34F", "#35B8A6", "#4AA3DF", "#5A6FE0", "#A05AE0", "#E06AB0", "#F0F0F0");

    /** A row of line colors: the theme's (crossed out), ten to pick from, and any other by its code. */
    void lineColors(String current, int x, int y, java.util.function.Consumer<String> pick) {
        Gfx g = ui.g;
        int size = 14;
        for (int i = -1; i < LINE_COLORS.size(); i++) {
            String hex = i < 0 ? "" : LINE_COLORS.get(i);
            int sx = x + (i + 1) * (size + 3);
            boolean on = hex.equalsIgnoreCase(current);
            g.fill(sx, y, size, size, ui.th.color(on ? "node_selected" : "panel_edge"));
            g.fill(sx + 1, y + 1, size - 2, size - 2, i < 0 ? ui.th.color("slot") : LinePath.color(hex));
            if (i < 0) {
                g.line(sx + 3, y + size - 3, sx + size - 3, y + 3, 1.5, ui.th.color("danger"));
            }
            ui.zone(sx, y, size, size, b -> pick.accept(hex), null);
        }
        int ox = x + (LINE_COLORS.size() + 1) * (size + 3);
        Integer own = LinePath.color(current);
        boolean other = own != null && LINE_COLORS.stream().noneMatch(current::equalsIgnoreCase);
        ui.glyph(Tr.t("Color code"), "edit", ox, y, size, size, () -> open(new Modals.Prompt(Tr.t("Line color"), current.isEmpty() ? "#" : current, false, text -> {
            String hex = text.trim().startsWith("#") ? text.trim() : "#" + text.trim();
            if (LinePath.color(hex) == null) {
                say(Tr.t("Not a color: %s", text), true);
            } else {
                pick.accept(hex);
            }
        })));
        if (other) {
            g.outline(ox - 1, y - 1, size + 2, size + 2, own);
        }
    }
}
