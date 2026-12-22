package com.itmecasey.barelyquesting.ui;

import com.itmecasey.barelyquesting.core.edit.EditOps;
import com.itmecasey.barelyquesting.core.model.Chapter;
import com.itmecasey.barelyquesting.core.model.Def;
import com.itmecasey.barelyquesting.core.model.ItemSpec;
import com.itmecasey.barelyquesting.core.model.Picture;
import com.itmecasey.barelyquesting.core.model.Quest;
import com.itmecasey.barelyquesting.core.progress.QuestEngine;
import com.itmecasey.barelyquesting.core.progress.QuestEngine.Status;
import com.itmecasey.barelyquesting.theme.Theme;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The pannable, zoomable node graph of one chapter: dependency lines, nodes by status, and (when editing) dragging and linking. */
final class GraphView {
    /** Pixels between two grid cells at zoom 1. */
    static final int CELL = 30;

    private final BookUi book;
    private final Map<String, double[]> view = new HashMap<>(); // chapter id -> panX, panY, zoom
    private int vx;
    private int vy;
    private int vw;
    private int vh;
    private Chapter current;

    private enum Drag { NONE, PAN, NODE, IMAGE, BOX }

    private Drag drag = Drag.NONE;
    private String dragQuest = "";
    private int dragStartX;
    private int dragStartY;
    private double dragPanX;
    private double dragPanY;
    private int dragNodeX;
    private int dragNodeY;
    private boolean dragMoved;
    private boolean center;
    private int dragImage = -1;
    private double dragImageX;
    private double dragImageY;
    private String flashQuest = "";
    private long flashUntil;

    private static final class LinkMarker {
        final Quest target;
        final Chapter chapter;
        final int x;
        final int y;
        final int size;

        LinkMarker(Quest target, Chapter chapter, int x, int y, int size) {
            this.target = target;
            this.chapter = chapter;
            this.x = x;
            this.y = y;
            this.size = size;
        }
    }

    private final List<LinkMarker> linkMarkers = new ArrayList<>();

    GraphView(BookUi book) {
        this.book = book;
    }

    private double[] v(Chapter c) {
        return view.computeIfAbsent(c.id, k -> new double[] {Double.NaN, 0, 1});
    }

    void centerOn(Quest q) {
        center = true;
        if (q != null) {
            Chapter c = book.st.book.chapterOf(q.id);
            if (c != null) {
                double[] v = v(c);
                v[0] = -q.x * CELL * v[2];
                v[1] = -q.y * CELL * v[2];
                center = false;
            }
        } else if (current != null) {
            v(current)[0] = Double.NaN;
        }
    }

    void flash(String questId) {
        flashQuest = questId == null ? "" : questId;
        flashUntil = ClientEnv.Holder.get().millis() + 2000;
    }

    private void ensureView(Chapter c) {
        double[] v = v(c);
        if (Double.isNaN(v[0])) {
            if (c.quests.isEmpty()) {
                v[0] = 0;
                v[1] = 0;
            } else {
                int minX = Integer.MAX_VALUE;
                int maxX = Integer.MIN_VALUE;
                int minY = Integer.MAX_VALUE;
                int maxY = Integer.MIN_VALUE;
                for (Quest q : c.quests) {
                    minX = Math.min(minX, q.x);
                    maxX = Math.max(maxX, q.x);
                    minY = Math.min(minY, q.y);
                    maxY = Math.max(maxY, q.y);
                }
                double needW = (maxX - minX) * CELL + book.ui.th.nodeSize + 24;
                double needH = (maxY - minY) * CELL + book.ui.th.nodeSize + 24;
                v[2] = Math.max(0.5, Math.min(1.0, Math.min(vw / needW, vh / needH)));
                v[0] = -(minX + maxX) / 2.0 * CELL * v[2];
                v[1] = -(minY + maxY) / 2.0 * CELL * v[2];
            }
        }
    }

    private int px(double[] v, double cellX) {
        return (int) Math.round(vx + vw / 2.0 + v[0] + cellX * CELL * v[2]);
    }

    private int py(double[] v, double cellY) {
        return (int) Math.round(vy + vh / 2.0 + v[1] + cellY * CELL * v[2]);
    }

    void render(Chapter c, int x, int y, int w, int h) {
        Ui ui = book.ui;
        Gfx g = ui.g;
        Theme th = ui.th;
        current = c;
        vx = x;
        vy = y;
        vw = w;
        vh = h;
        ensureView(c);
        double[] v = v(c);
        th.draw(g, "panel_inset", x, y, w, h);
        ui.clip(x + 1, y + 1, w - 2, h - 2);
        if (Picture.validTexture(c.background)) {
            g.sprite(c.background, x + 1, y + 1, w - 2, h - 2, 0, 0, 1, 1, 1, 1);
        }
        images(g, th, c, v);
        int lineSize = Math.max(14, (int) Math.round(th.nodeSize * v[2]));

        // a line grid behind the quests when the theme gives one (the banner style); a transparent `grid` color turns it off
        int gridColor = th.color("grid");
        if ((gridColor >>> 24) != 0) {
            int step = Math.max(8, (int) Math.round(CELL * v[2] * th.gridCells));
            int ox = Math.floorMod(px(v, 0) - x, step);
            int oy = Math.floorMod(py(v, 0) - y, step);
            for (int gx = x + ox; gx < x + w; gx += step) {
                g.fill(gx, y, 1, h, gridColor);
            }
            for (int gy = y + oy; gy < y + h; gy += step) {
                g.fill(x, gy, w, 1, gridColor);
            }
        }

        // grid dots in edit mode
        if (book.editing) {
            int step = Math.max(8, (int) (CELL * v[2]));
            int ox = Math.floorMod(px(v, 0) - x, step);
            int oy = Math.floorMod(py(v, 0) - y, step);
            for (int gx = x + ox; gx < x + w; gx += step) {
                for (int gy = y + oy; gy < y + h; gy += step) {
                    g.fill(gx, gy, 1, 1, 0x40FFFFFF);
                }
            }
        }

        // background zone: pan, add quest on right-click when editing
        ui.zone(x, y, w, h, b -> pressed(c, b), d -> zoom(c, d));

        // lines: only between quests of this chapter. A dependency on another chapter gets a clickable link marker below.
        java.util.Set<String> inChapter = new java.util.HashSet<>();
        for (Quest q : c.quests) {
            inChapter.add(q.id);
        }
        linkMarkers.clear();
        int mSize = Math.max(12, lineSize * 3 / 4);
        for (Quest q : c.quests) {
            if (!book.st.isVisible(q)) {
                continue;
            }
            int crossIdx = 0;
            for (String dep : q.dependencies) {
                Quest d = book.st.book.quest(dep);
                if (d == null || q.hideLines && !book.editing || !book.st.isVisible(d)) {
                    continue;
                }
                boolean done = book.st.engine().dependencyMet(book.st.teamId, q, dep);
                Integer chosen = LinePath.color(q.lineColor.isEmpty() ? c.lineColor : q.lineColor);
                int lc = chosen != null ? (done ? chosen : LinePath.dim(chosen)) : done ? th.color("line_done") : th.color("line");
                if (!inChapter.contains(dep)) {
                    Chapter dc = book.st.book.chapterOf(dep);
                    if (dc != null) {
                        int qcx = px(v, q.x);
                        int qcy = py(v, q.y);
                        int mcx = qcx - lineSize - mSize / 2;
                        int mcy = qcy + crossIdx * (mSize + 3);
                        hline(g, mcx + mSize / 2, qcx - lineSize / 2, qcy, Math.max(2, (int) Math.round(2 * v[2])), lc);
                        if (mcy != qcy) {
                            vline(g, mcx + mSize / 2, Math.min(mcy, qcy), Math.max(mcy, qcy), Math.max(2, (int) Math.round(2 * v[2])), lc);
                        }
                        linkMarkers.add(new LinkMarker(d, dc, mcx - mSize / 2, mcy - mSize / 2, mSize));
                        crossIdx++;
                    }
                    continue;
                }
                line(g, c.lines, v, lineSize, d, q, lc);
            }
        }
        // cross-chapter link markers
        LinkMarker hoverLink = null;
        for (LinkMarker m : linkMarkers) {
            if (m.x + m.size < x || m.y + m.size < y || m.x > x + w || m.y > y + h) {
                continue;
            }
            if (th.sprite("node_link") != null) {
                th.draw(g, "node_link", m.x, m.y, m.size, m.size);
            } else {
                NodeShape.draw(g, "plaque", m.x, m.y, m.size, th.color("panel"), book.st.engine().isComplete(book.st.teamId, m.target.id) ? th.color("line_done") : th.color("accent"));
            }
            int icon = Math.max(8, m.size * 3 / 5);
            g.item(m.chapter.icon, m.x + (m.size - icon) / 2, m.y + (m.size - icon) / 2, icon);
            if (ui.hover(m.x, m.y, m.size, m.size)) {
                hoverLink = m;
            }
        }
        // nodes
        List<Quest> hoverList = new ArrayList<>();
        for (Quest q : c.quests) {
            if (!book.st.isVisible(q)) {
                continue;
            }
            int cx = px(v, q.x);
            int cy = py(v, q.y);
            if (drag == Drag.NODE && dragMoved && (q.id.equals(dragQuest) || book.marked.contains(q.id) && book.marked.contains(dragQuest))) {
                Quest lead = book.st.book.quest(dragQuest);
                cx += lead == null ? 0 : dragNodeX - px(v, lead.x);
                cy += lead == null ? 0 : dragNodeY - py(v, lead.y);
            }
            int size = nodeSize(q, v);
            if (cx + size < x || cy + size < y || cx - size > x + w || cy - size > y + h) {
                continue;
            }
            Status s = book.st.status(q);
            int nx = cx - size / 2;
            int ny = cy - size / 2;
            String node = "node_" + s.name().toLowerCase(java.util.Locale.ROOT);
            String shape = q.shape.isEmpty() ? c.shape : q.shape;
            if (shape.isEmpty() || shape.equals(NodeShape.TILE) || !NodeShape.ALL.contains(shape)) {
                th.draw(g, node, nx, ny, size, size);
            } else {
                NodeShape.draw(g, shape, nx, ny, size, th.color(node), th.color("panel_edge"));
            }
            if (book.marked.contains(q.id)) {
                g.outline(nx - 1, ny - 1, size + 2, size + 2, th.color("accent"));
            }
            int icon = Math.max(10, size * 3 / 5);
            g.item(q.icon, cx - icon / 2, cy - icon / 2, icon);
            if (q.id.equals(book.selected)) {
                g.outline(nx - 2, ny - 2, size + 4, size + 4, th.color("node_selected"));
            }
            if (q.id.equals(book.linkFrom)) {
                g.outline(nx - 3, ny - 3, size + 6, size + 6, th.color("accent"));
            }
            if (q.id.equals(flashQuest) && ui.now < flashUntil && ((ui.now / 150) % 2 == 0)) {
                g.outline(nx - 4, ny - 4, size + 8, size + 8, th.color("accent"));
            }
            if (s == Status.COMPLETE) {
                int pulse = (ui.now / 400) % 2 == 0 ? th.color("accent") : th.color("title");
                g.fill(nx + size - 7, ny - 2, 9, 9, 0xFF101015);
                g.fill(nx + size - 6, ny - 1, 7, 7, pulse);
            }
            if (q.optional) {
                g.fill(nx - 1, ny - 1, 5, 5, th.color("text_muted"));
            }
            if (ui.hover(nx, ny, size, size)) {
                hoverList.add(q);
            }
        }
        if (drag == Drag.BOX) {
            int left = Math.min(dragStartX, ui.mx);
            int top = Math.min(dragStartY, ui.my);
            g.outline(left, top, Math.abs(ui.mx - dragStartX) + 1, Math.abs(ui.my - dragStartY) + 1, th.color("accent"));
        }
        ui.unclip();
        // zone for nodes: topmost, so registered after the background; click handled by hit test
        ui.zone(x, y, w, h, b -> pressed(c, b), d -> zoom(c, d));

        if (hoverLink != null && drag != Drag.PAN) {
            g.tooltip(List.of(Tr.text(hoverLink.target.title), Tr.t("Chapter: %s", Tr.text(hoverLink.chapter.title)), Tr.t("Click to jump")), ui.mx, ui.my);
        } else if (!hoverList.isEmpty() && drag != Drag.PAN) {
            Quest q = hoverList.get(hoverList.size() - 1);
            g.tooltip(tooltip(q), ui.mx, ui.my);
        }
        g.text(Math.round(v[2] * 100) + "%", x + w - 34, y + h - 11, th.color("text_muted"), 0);
    }

    /** Screen box of a picture: x, y, width, height. */
    private int[] imageBox(double[] v, Picture p, double cx, double cy) {
        int iw = Math.max(1, (int) Math.round(p.w * CELL * v[2]));
        int ih = Math.max(1, (int) Math.round(p.h * CELL * v[2]));
        return new int[] {px(v, cx) - iw / 2, py(v, cy) - ih / 2, iw, ih};
    }

    private void images(Gfx g, Theme th, Chapter c, double[] v) {
        for (int i = 0; i < c.images.size(); i++) {
            Picture p = c.images.get(i);
            boolean moving = drag == Drag.IMAGE && dragMoved && i == dragImage;
            int[] b = imageBox(v, p, moving ? dragImageX : p.x, moving ? dragImageY : p.y);
            if (b[0] + b[2] < vx || b[1] + b[3] < vy || b[0] > vx + vw || b[1] > vy + vh) {
                continue;
            }
            if (Picture.validTexture(p.texture)) {
                g.sprite(p.texture, b[0], b[1], b[2], b[3], 0, 0, 1, 1, 1, 1);
            }
            if (book.editing) {
                g.outline(b[0], b[1], b[2], b[3], th.color(moving ? "accent" : "panel_edge"));
            }
        }
    }

    private int imageAt(Chapter c, int mx, int my) {
        double[] v = v(c);
        for (int i = c.images.size() - 1; i >= 0; i--) {
            Picture p = c.images.get(i);
            int[] b = imageBox(v, p, p.x, p.y);
            if (mx >= b[0] && my >= b[1] && mx < b[0] + b[2] && my < b[1] + b[3]) {
                return i;
            }
        }
        return -1;
    }

    void addImageAtCenter() {
        Chapter c = book.chapter();
        if (c == null) {
            return;
        }
        double[] v = v(c);
        double cx = half(-v[0] / (CELL * v[2]));
        double cy = half(-v[1] / (CELL * v[2]));
        book.open(new Modals.Prompt(Tr.t("Texture"), "", false, name -> {
            String texture = name.trim();
            if (texture.isEmpty()) {
                return;
            }
            if (!Picture.validTexture(texture)) {
                book.say(Tr.t("Not a texture path: %s", texture), true);
                return;
            }
            Chapter copy = c.headerCopy();
            Picture p = new Picture(texture);
            p.x = cx;
            p.y = cy;
            copy.images.add(p);
            book.st.edit(EditOps.putChapter(copy, null));
        }));
    }

    private static double half(double cells) {
        return Math.round(cells * 2) / 2.0;
    }

    private List<String> tooltip(Quest q) {
        List<String> t = new ArrayList<>();
        t.add(Tr.text(q.title));
        Status s = book.st.status(q);
        t.add(s.name().substring(0, 1) + s.name().substring(1).toLowerCase(java.util.Locale.ROOT));
        for (Def task : book.st.detailsHidden(q) ? List.<Def>of() : q.tasks) {
            long have = book.st.taskProgress(q, task);
            long need = QuestEngine.targetOf(task);
            if (need > 1) {
                t.add(have + "/" + need);
            }
        }
        if (ClientEnv.Holder.get().advancedTooltips()) {
            t.add(q.id);
        }
        return t;
    }

    private void line(Gfx g, String style, double[] v, int size, Quest from, Quest to, int color) {
        int ax = px(v, from.x);
        int ay = py(v, from.y);
        int bx = px(v, to.x);
        int by = py(v, to.y);
        if (Math.max(ax, bx) < vx || Math.min(ax, bx) > vx + vw || Math.max(ay, by) < vy || Math.min(ay, by) > vy + vh) {
            return;
        }
        LinePath.draw(g, LinePath.points(style, ax, ay, bx, by, size / 2.0), Math.max(3, 5 * v[2]), color, vx, vy, vw, vh);
    }

    private static void hline(Gfx g, int x1, int x2, int y, int t, int color) {
        g.fill(Math.min(x1, x2), y - t / 2, Math.abs(x2 - x1) + 1, t, color);
    }

    private static void vline(Gfx g, int x, int y1, int y2, int t, int color) {
        g.fill(x - t / 2, Math.min(y1, y2), t, Math.abs(y2 - y1) + 1, color);
    }

    private LinkMarker linkAt(int mx, int my) {
        for (LinkMarker m : linkMarkers) {
            if (mx >= m.x && mx < m.x + m.size && my >= m.y && my < m.y + m.size) {
                return m;
            }
        }
        return null;
    }

    private Quest nodeAt(Chapter c, int mx, int my) {
        double[] v = v(c);
        Quest hit = null;
        for (Quest q : c.quests) {
            if (!book.st.isVisible(q)) {
                continue;
            }
            int cx = px(v, q.x);
            int cy = py(v, q.y);
            int size = nodeSize(q, v);
            if (mx >= cx - size / 2 && mx < cx + size / 2 && my >= cy - size / 2 && my < cy + size / 2) {
                hit = q;
            }
        }
        return hit;
    }

    private void pressed(Chapter c, int button) {
        Ui ui = book.ui;
        LinkMarker lm = linkAt(ui.mx, ui.my);
        if (lm != null && button == 0 && !book.editing) {
            ui.g.sound(ui.th.sound("click"), 1.0f);
            book.openOn(lm.target.id);
            flash(lm.target.id);
            return;
        }
        Quest hit = nodeAt(c, ui.mx, ui.my);
        if (hit != null) {
            ui.g.sound(ui.th.sound("click"), 1.0f);
            if (book.linkFrom != null && book.editing) {
                toggleLink(book.linkFrom, hit);
                book.linkFrom = null;
                return;
            }
            if (button == 1) {
                book.select(hit.id);
                return;
            }
            if (book.editing && ui.shift) {
                if (!book.marked.remove(hit.id)) {
                    book.marked.add(hit.id);
                }
                return;
            }
            if (!book.marked.contains(hit.id)) {
                book.marked.clear();
            }
            book.select(hit.id);
            if (book.editing) {
                drag = Drag.NODE;
                dragQuest = hit.id;
                dragStartX = ui.mx;
                dragStartY = ui.my;
                dragMoved = false;
                dragNodeX = px(v(c), hit.x);
                dragNodeY = py(v(c), hit.y);
            }
            return;
        }
        int image = book.editing ? imageAt(c, ui.mx, ui.my) : -1;
        if (image >= 0 && button == 1) {
            book.open(new Modals.ImageEdit(c.id, image));
            return;
        }
        if (image >= 0 && button == 0 && book.linkFrom == null) {
            drag = Drag.IMAGE;
            dragImage = image;
            dragStartX = ui.mx;
            dragStartY = ui.my;
            dragMoved = false;
            return;
        }
        if (book.editing && button == 1) {
            double[] v = v(c);
            int cellX = (int) Math.round((ui.mx - px(v, 0)) / (CELL * v[2]));
            int cellY = (int) Math.round((ui.my - py(v, 0)) / (CELL * v[2]));
            newQuest(c, cellX, cellY);
            return;
        }
        if (button == 0 && book.linkFrom != null) {
            book.linkFrom = null;
        }
        if (book.editing && ui.shift && button == 0) {
            drag = Drag.BOX;
            dragStartX = ui.mx;
            dragStartY = ui.my;
            return;
        }
        book.marked.clear();
        drag = Drag.PAN;
        dragStartX = ui.mx;
        dragStartY = ui.my;
        double[] v = v(c);
        dragPanX = v[0];
        dragPanY = v[1];
    }

    boolean dragged(int mx, int my) {
        if (current == null || drag == Drag.NONE) {
            return false;
        }
        double[] v = v(current);
        if (drag == Drag.PAN) {
            v[0] = dragPanX + (mx - dragStartX);
            v[1] = dragPanY + (my - dragStartY);
            return true;
        }
        if (drag == Drag.BOX) {
            return true;
        }
        if (Math.abs(mx - dragStartX) + Math.abs(my - dragStartY) > 3) {
            dragMoved = true;
        }
        if (drag == Drag.IMAGE) {
            if (dragMoved && dragImage < current.images.size()) {
                Picture p = current.images.get(dragImage);
                dragImageX = p.x + (mx - dragStartX) / (CELL * v[2]);
                dragImageY = p.y + (my - dragStartY) / (CELL * v[2]);
            }
            return true;
        }
        if (dragMoved) {
            Quest q = book.st.book.quest(dragQuest);
            if (q != null) {
                dragNodeX = px(v, q.x) + (mx - dragStartX);
                dragNodeY = py(v, q.y) + (my - dragStartY);
            }
        }
        return true;
    }

    boolean released(int mx, int my) {
        Drag d = drag;
        drag = Drag.NONE;
        if (d == Drag.BOX && current != null) {
            double[] v = v(current);
            for (Quest q : current.quests) {
                int cx = px(v, q.x);
                int cy = py(v, q.y);
                if (cx >= Math.min(mx, dragStartX) && cx <= Math.max(mx, dragStartX) && cy >= Math.min(my, dragStartY) && cy <= Math.max(my, dragStartY)) {
                    book.marked.add(q.id);
                }
            }
        }
        if (d == Drag.NODE && dragMoved && current != null) {
            Quest q = book.st.book.quest(dragQuest);
            double[] v = v(current);
            if (q != null) {
                int cx = (int) Math.round((dragNodeX - px(v, 0)) / (CELL * v[2]));
                int cy = (int) Math.round((dragNodeY - py(v, 0)) / (CELL * v[2]));
                if (cx != q.x || cy != q.y) {
                    List<com.google.gson.JsonObject> ops = new ArrayList<>();
                    for (Quest o : current.quests) {
                        if (o == q || book.marked.contains(q.id) && book.marked.contains(o.id)) {
                            Quest moved = o.copy();
                            moved.x += cx - q.x;
                            moved.y += cy - q.y;
                            ops.add(EditOps.putQuest(current.id, moved, null));
                        }
                    }
                    book.st.edit(ops.size() == 1 ? ops.get(0) : EditOps.batch(ops));
                }
            }
        }
        if (d == Drag.IMAGE && dragMoved && current != null && dragImage < current.images.size()) {
            Chapter copy = current.headerCopy();
            Picture p = copy.images.get(dragImage);
            p.x = half(dragImageX);
            p.y = half(dragImageY);
            book.st.edit(EditOps.putChapter(copy, null));
        }
        dragMoved = false;
        return d != Drag.NONE;
    }

    private void zoom(Chapter c, double amount) {
        double[] v = v(c);
        double old = v[2];
        double nz = Math.max(0.5, Math.min(2.0, old * Math.pow(1.12, amount)));
        // keep the point under the mouse fixed
        double mxRel = book.ui.mx - (vx + vw / 2.0 + v[0]);
        double myRel = book.ui.my - (vy + vh / 2.0 + v[1]);
        v[0] -= mxRel * (nz / old - 1);
        v[1] -= myRel * (nz / old - 1);
        v[2] = nz;
    }

    private int nodeSize(Quest q, double[] v) {
        return Math.max(14, (int) Math.round(book.ui.th.nodeSize * q.size * v[2]));
    }

    // ---- editing helpers ----

    private static final String CLIP = "barelyquesting";

    /** The marked quests, or the open one when none are marked. */
    List<Quest> picked() {
        List<Quest> out = new ArrayList<>();
        Chapter c = book.chapter();
        for (Quest q : c == null ? List.<Quest>of() : c.quests) {
            if (book.marked.isEmpty() ? q.id.equals(book.selected) : book.marked.contains(q.id)) {
                out.add(q);
            }
        }
        return out;
    }

    void copy(Gfx g) {
        List<Quest> quests = picked();
        if (quests.isEmpty()) {
            book.say(Tr.t("No quest selected"), true);
            return;
        }
        com.google.gson.JsonArray a = new com.google.gson.JsonArray();
        quests.forEach(q -> a.add(q.toJson()));
        com.google.gson.JsonObject o = new com.google.gson.JsonObject();
        o.add(CLIP, a);
        g.setClipboard(o.toString());
        book.say(quests.size() == 1 ? Tr.t("Copied 1 quest") : Tr.t("Copied %s quests", quests.size()), false);
    }

    /** Puts the copied quests in the middle of the view with new ids; links between them stay, links to others stay where they exist. */
    void paste(Gfx g) {
        Chapter c = book.chapter();
        List<Quest> quests = new ArrayList<>();
        try {
            for (com.google.gson.JsonElement e : com.itmecasey.barelyquesting.core.Json.arr(com.itmecasey.barelyquesting.core.Json.parseObject(g.clipboard()), CLIP)) {
                quests.add(Quest.fromJson(e.getAsJsonObject()));
            }
        } catch (RuntimeException e) {
            quests.clear();
        }
        if (c == null || quests.isEmpty()) {
            book.say(Tr.t("No copied quests to paste"), true);
            return;
        }
        int minX = quests.stream().mapToInt(q -> q.x).min().orElse(0);
        int maxX = quests.stream().mapToInt(q -> q.x).max().orElse(0);
        int minY = quests.stream().mapToInt(q -> q.y).min().orElse(0);
        int maxY = quests.stream().mapToInt(q -> q.y).max().orElse(0);
        double[] v = v(c);
        int dx = (int) Math.round(-v[0] / (CELL * v[2])) - (minX + maxX) / 2;
        int dy = (int) Math.round(-v[1] / (CELL * v[2])) - (minY + maxY) / 2;
        final int down = dy;
        for (int tries = 0; tries < 200; tries++) {
            final int right = dx;
            if (quests.stream().noneMatch(q -> occupied(c, q.x + right, q.y + down))) {
                break;
            }
            dx++;
        }
        Map<String, String> ids = new HashMap<>();
        for (Quest q : quests) {
            String id = book.st.book.newQuestId();
            while (ids.containsValue(id)) {
                id = book.st.book.newQuestId();
            }
            ids.put(q.id, id);
        }
        List<com.google.gson.JsonObject> ops = new ArrayList<>();
        List<com.google.gson.JsonObject> links = new ArrayList<>();
        for (Quest q : quests) {
            q.id = ids.get(q.id);
            q.x += dx;
            q.y += down;
            q.dependencies.replaceAll(d -> ids.getOrDefault(d, d));
            Quest bare = q.copy();
            bare.dependencies.clear();
            ops.add(EditOps.putQuest(c.id, bare, null));
            if (!q.dependencies.isEmpty()) {
                links.add(EditOps.putQuest(c.id, q, null));
            }
        }
        ops.addAll(links);
        book.st.edit(EditOps.batch(ops));
        book.marked.clear();
        book.marked.addAll(ids.values());
    }

    void deletePicked() {
        List<Quest> quests = picked();
        if (quests.isEmpty()) {
            return;
        }
        String title = quests.size() == 1 ? Tr.t("Delete \"%s\"?", quests.get(0).title) : Tr.t("Delete %s quests?", quests.size());
        book.open(new Modals.Confirm(title, "", () -> {
            List<com.google.gson.JsonObject> ops = new ArrayList<>();
            quests.forEach(q -> ops.add(EditOps.removeQuest(q.id)));
            book.st.edit(ops.size() == 1 ? ops.get(0) : EditOps.batch(ops));
            book.marked.clear();
            book.select("");
        }));
    }

    void addQuestAtCenter() {
        Chapter c = book.chapter();
        if (c == null) {
            return;
        }
        double[] v = v(c);
        int cellX = (int) Math.round(-v[0] / (CELL * v[2]));
        int cellY = (int) Math.round(-v[1] / (CELL * v[2]));
        while (occupied(c, cellX, cellY)) {
            cellX++;
        }
        newQuest(c, cellX, cellY);
    }

    private boolean occupied(Chapter c, int x, int y) {
        for (Quest q : c.quests) {
            if (q.x == x && q.y == y) {
                return true;
            }
        }
        return false;
    }

    private void newQuest(Chapter c, int cellX, int cellY) {
        Quest q = new Quest(book.st.book.newQuestId());
        q.title = "New Quest";
        q.icon = ItemSpec.of("minecraft:book");
        q.x = cellX;
        q.y = cellY;
        q.tasks.add(Def.of("t0", "checkmark").with("text", "Check this off"));
        book.st.edit(EditOps.putQuest(c.id, q, null));
        book.pendingSelect = q.id;
    }

    private void toggleLink(String from, Quest to) {
        if (from.equals(to.id)) {
            return;
        }
        Quest copy = to.copy();
        if (copy.dependencies.contains(from)) {
            copy.dependencies.remove(from);
        } else {
            if (book.st.book.reaches(from, to.id, new java.util.HashSet<>())) {
                book.say(Tr.t("That would make a loop"), true);
                return;
            }
            copy.dependencies.add(from);
        }
        Chapter c = book.st.book.chapterOf(to.id);
        book.st.edit(EditOps.putQuest(c.id, copy, null));
    }
}
