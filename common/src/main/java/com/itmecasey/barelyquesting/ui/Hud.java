package com.itmecasey.barelyquesting.ui;

import com.itmecasey.barelyquesting.core.model.Chapter;
import com.itmecasey.barelyquesting.core.model.Def;
import com.itmecasey.barelyquesting.core.model.ItemSpec;
import com.itmecasey.barelyquesting.core.model.Quest;
import com.itmecasey.barelyquesting.core.progress.QuestEngine;
import com.itmecasey.barelyquesting.theme.Theme;
import com.itmecasey.barelyquesting.theme.ThemeManager;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** The in-game overlay: the pinned-quest tracker in the top left and themed toasts in the top right. */
public final class Hud {
    private static final long TOAST_MS = 5000;
    static final int WIDTH = 150;
    private static final int MARGIN = 6;
    /** Height of the tracker the last time it was drawn, so it can sit against the bottom of the screen. */
    private static int lastHeight = 40;

    private Hud() {
    }

    /** Draws toasts over the book (the HUD overlay draws them when the book is closed). */
    public static void renderToasts(Ui ui) {
        drawToasts(ui.g, ui.th, ui.now);
    }

    public static void render(Gfx g) {
        ClientState st = ClientState.get();
        Theme th = ThemeManager.current();
        long now = ClientEnv.Holder.get().millis();
        g.font(th.font);
        if (st.pendingSound != null) {
            g.sound(st.pendingSound, 1.0f);
            st.pendingSound = null;
        }
        drawToasts(g, th, now);
        if (!st.hud || !st.connected) {
            return;
        }
        renderTracker(g, st, th);
    }

    /** {@code "x,y"} in percent, each held between 0 and 100; anything unreadable is the top left corner. */
    static double[] parsePosition(String s) {
        double[] out = {0, 0};
        String[] parts = s == null ? new String[0] : s.split(",");
        if (parts.length == 2) {
            try {
                double px = Double.parseDouble(parts[0].trim());
                double py = Double.parseDouble(parts[1].trim());
                if (Double.isFinite(px) && Double.isFinite(py)) {
                    out[0] = Math.max(0, Math.min(100, px));
                    out[1] = Math.max(0, Math.min(100, py));
                }
            } catch (NumberFormatException ignored) {
                // keep the corner
            }
        }
        return out;
    }

    static String formatPosition(double x, double y) {
        return Math.round(x * 10) / 10.0 + "," + Math.round(y * 10) / 10.0;
    }

    /** The tracker's box on this screen: x, y, width, height. */
    static int[] box(Gfx g, ClientState st) {
        int freeW = Math.max(0, g.width() - WIDTH - MARGIN * 2);
        int freeH = Math.max(0, g.height() - lastHeight - MARGIN * 2);
        return new int[] {MARGIN + (int) Math.round(freeW * st.hudX / 100), MARGIN + (int) Math.round(freeH * st.hudY / 100), WIDTH, lastHeight};
    }

    /** Moves the tracker so its corner is at a point of the screen. */
    static void moveTo(Gfx g, ClientState st, int x, int y) {
        int freeW = Math.max(1, g.width() - WIDTH - MARGIN * 2);
        int freeH = Math.max(1, g.height() - lastHeight - MARGIN * 2);
        st.hudX = Math.max(0, Math.min(100, (x - MARGIN) * 100.0 / freeW));
        st.hudY = Math.max(0, Math.min(100, (y - MARGIN) * 100.0 / freeH));
    }

    /** Draws the tracked chapter and the pinned quests; returns whether there was anything to draw. */
    static boolean renderTracker(Gfx g, ClientState st, Theme th) {
        int[] at = box(g, st);
        int end = drawTracker(g, st, th, at[0], at[1], WIDTH);
        if (end > at[1]) {
            lastHeight = Math.max(14, end - at[1] - 3);
        }
        return end > at[1];
    }

    private static int drawTracker(Gfx g, ClientState st, Theme th, int x, int y, int w) {
        if (!st.trackedChapter.isEmpty()) {
            y = renderTrackedChapter(g, st, th, x, y, w);
        }
        for (String id : st.pinned) {
            Quest q = st.book.quest(id);
            if (q == null || !st.isVisible(q)) {
                continue;
            }
            QuestEngine.Status s = st.status(q);
            if (s == QuestEngine.Status.CLAIMED) {
                continue;
            }
            int h = 14 + 11 * Math.max(1, Math.min(3, q.tasks.size()));
            g.fill(x, y, w, h, 0x90000000);
            g.fill(x, y, 2, h, s == QuestEngine.Status.COMPLETE ? th.color("accent") : th.color("node_available"));
            g.item(q.icon, x + 4, y + 1, 10);
            g.text(trim(g, Tr.text(q.title), w - 22), x + 17, y + 3, onDark(th.color("title")), Gfx.SHADOW);
            int ty = y + 14;
            int shown = 0;
            for (Def t : q.tasks) {
                if (shown >= 3) {
                    break;
                }
                long have = st.taskProgress(q, t);
                long need = QuestEngine.targetOf(t);
                if (have >= need && q.tasks.size() > 1) {
                    continue;
                }
                String text = TaskText.task(g, t);
                String num = need > 1 ? " " + have + "/" + need : (have >= need ? " done" : "");
                taskLine(g, th, t, text, num, x + 5, ty, w - 8, have >= need);
                ty += 11;
                shown++;
            }
            if (s == QuestEngine.Status.COMPLETE) {
                g.text(Tr.t("Ready to claim"), x + 5, ty, onDark(th.color("accent")), Gfx.SHADOW);
            }
            y += h + 3;
        }
        return y;
    }

    private static int renderTrackedChapter(Gfx g, ClientState st, Theme th, int x, int y, int w) {
        Chapter ch = st.book.chapter(st.trackedChapter);
        if (ch == null) {
            return y;
        }
        List<Quest> next = new ArrayList<>();
        boolean anyUnfinished = false;
        for (Quest q : ch.quests) {
            if (!st.isVisible(q)) {
                continue;
            }
            QuestEngine.Status s = st.status(q);
            if (s != QuestEngine.Status.CLAIMED && s != QuestEngine.Status.COMPLETE) {
                anyUnfinished = true;
                if (s == QuestEngine.Status.AVAILABLE || s == QuestEngine.Status.IN_PROGRESS) {
                    next.add(q);
                }
            }
        }
        if (!anyUnfinished) {
            st.trackedChapter = "";
            st.saveSettings();
            return y;
        }
        Map<String, Integer> depth = new HashMap<>();
        next.sort(Comparator.<Quest>comparingInt(q -> questDepth(st, q, depth, 0))
                .thenComparingInt(q -> q.y)
                .thenComparingInt(q -> q.x));
        g.fill(x, y, w, 13, 0xA0000000);
        g.fill(x, y, 2, 13, th.color("accent"));
        g.item(ch.icon, x + 4, y + 1, 10);
        g.text(trim(g, Tr.text(ch.title), w - 22), x + 17, y + 3, onDark(th.color("accent")), Gfx.BOLD | Gfx.SHADOW);
        y += 14;
        int shown = 0;
        for (Quest q : next) {
            if (shown >= 3) {
                break;
            }
            List<String> descLines = q.description.isEmpty() ? List.of() : wrap(g, q.description, w - 10, 2);
            int h = 14 + descLines.size() * 10 + 11 * Math.max(1, Math.min(2, q.tasks.size()));
            g.fill(x, y, w, h, 0x90000000);
            g.fill(x, y, 2, h, th.color("node_available"));
            g.item(q.icon, x + 4, y + 1, 10);
            g.text(trim(g, Tr.text(q.title), w - 22), x + 17, y + 3, onDark(th.color("title")), Gfx.SHADOW);
            int ty = y + 14;
            for (String dl : descLines) {
                g.text(dl, x + 5, ty, onDark(th.color("text_muted")), Gfx.SHADOW);
                ty += 10;
            }
            int tShown = 0;
            for (Def t : q.tasks) {
                if (tShown >= 2) {
                    break;
                }
                long have = st.taskProgress(q, t);
                long need = QuestEngine.targetOf(t);
                String text = TaskText.task(g, t);
                String num = need > 1 ? " " + have + "/" + need : (have >= need ? " done" : "");
                taskLine(g, th, t, text, num, x + 5, ty, w - 8, have >= need);
                ty += 11;
                tShown++;
            }
            y += h + 3;
            shown++;
        }
        return y;
    }

    private static void taskLine(Gfx g, Theme th, Def t, String text, String num, int x, int y, int w, boolean done) {
        ItemSpec icon = TaskText.icon(t);
        if (icon != null) {
            g.item(icon.withCount(1), x, y - 1, 10);
            x += 12;
            w -= 12;
        }
        g.text(trim(g, text, w - g.textWidth(num, 0)) + num, x, y, onDark(th.color(done ? "success" : "text")), Gfx.SHADOW);
    }

    private static int questDepth(ClientState st, Quest q, Map<String, Integer> memo, int guard) {
        if (guard > 32) {
            return 0;
        }
        Integer cached = memo.get(q.id);
        if (cached != null) {
            return cached;
        }
        int best = 0;
        for (String dep : q.dependencies) {
            Quest d = st.book.quest(dep);
            if (d != null) {
                best = Math.max(best, questDepth(st, d, memo, guard + 1) + 1);
            }
        }
        memo.put(q.id, best);
        return best;
    }

    private static List<String> wrap(Gfx g, String text, int maxW, int maxLines) {
        List<String> out = new ArrayList<>();
        String clean = text.replace('\n', ' ').trim();
        String[] words = clean.split("\\s+");
        StringBuilder line = new StringBuilder();
        for (String word : words) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            if (g.textWidth(candidate, 0) <= maxW || line.length() == 0) {
                line.setLength(0);
                line.append(candidate);
            } else {
                out.add(line.toString());
                if (out.size() >= maxLines) {
                    return out;
                }
                line.setLength(0);
                line.append(word);
            }
        }
        if (line.length() > 0 && out.size() < maxLines) {
            out.add(trim(g, line.toString(), maxW));
        }
        return out;
    }

    private static String trim(Gfx g, String s, int w) {
        if (g.textWidth(s, 0) <= w) {
            return s;
        }
        int n = s.length();
        while (n > 0 && g.textWidth(s.substring(0, n) + "..", 0) > w) {
            n--;
        }
        return s.substring(0, n) + "..";
    }

    /** The tracker has a dark backing in every theme, so a light theme's dark text turns light here. */
    private static int onDark(int argb) {
        return Gfx.light(argb) < 0x80 ? 0xFFF0F0F5 : argb;
    }

    private static void drawToasts(Gfx g, Theme th, long now) {
        ClientState st = ClientState.get();
        Iterator<ClientState.Toast> it = st.toasts.iterator();
        while (it.hasNext()) {
            if (now - it.next().shownAt > TOAST_MS) {
                it.remove();
            }
        }
        int y = 6;
        int w = 160;
        for (ClientState.Toast t : st.toasts) {
            long age = now - t.shownAt;
            int slide = age < 250 ? (int) ((250 - age) * w / 250) : (age > TOAST_MS - 250 ? (int) ((age - (TOAST_MS - 250)) * w / 250) : 0);
            int x = g.width() - w - 6 + slide;
            th.draw(g, "panel", x, y, w, 30);
            g.text(trim(g, t.text, w - 12), x + 6, y + 6, th.color("accent"), 0);
            g.text(trim(g, Tr.text(t.title), w - 12), x + 6, y + 17, th.color("title"), Gfx.SHADOW);
            y += 33;
        }
    }
}
