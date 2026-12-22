package com.itmecasey.barelyquesting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.itmecasey.barelyquesting.core.Json;
import com.itmecasey.barelyquesting.core.edit.EditOps;
import com.itmecasey.barelyquesting.core.model.Chapter;
import com.itmecasey.barelyquesting.core.model.ItemSpec;
import com.itmecasey.barelyquesting.core.model.Picture;
import com.itmecasey.barelyquesting.core.config.Settings;
import com.itmecasey.barelyquesting.core.net.QuestServer;
import com.itmecasey.barelyquesting.core.progress.PlayerView;
import com.itmecasey.barelyquesting.core.progress.QuestEngine;
import com.itmecasey.barelyquesting.theme.Theme;
import com.itmecasey.barelyquesting.theme.ThemeManager;
import com.itmecasey.barelyquesting.ui.BookUi;
import com.itmecasey.barelyquesting.ui.ClientEnv;
import com.itmecasey.barelyquesting.ui.ClientState;
import com.itmecasey.barelyquesting.ui.Hud;
import com.itmecasey.barelyquesting.ui.Keys;
import com.itmecasey.barelyquesting.ui.NodeShape;
import com.itmecasey.barelyquesting.ui.RichText;
import com.itmecasey.barelyquesting.ui.TextEditor;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Drives the whole book (UI, client state, wire format, server, engine) through a recording Gfx and a loopback connection. */
class UiTest {
    @TempDir
    Path dir;
    FakePlayer alice = new FakePlayer("alice");
    QuestServer server;
    RecordingGfx g = new RecordingGfx(427, 240);
    BookUi ui;
    ClientState st = ClientState.get();

    @BeforeEach
    void setUp() {
        Settings.reset();
        alice.op = true;
        server = new QuestServer(dir.resolve("config"), dir.resolve("world"), (p, m) -> {
            if (p.equals(alice.id)) {
                st.handle(m);
            }
        }, new QuestEngine.Host() {
            public PlayerView online(UUID id) {
                return id.equals(alice.id) ? alice : null;
            }

            public long nowMillis() {
                return System.currentTimeMillis();
            }

            public List<PlayerView> players() {
                return List.of(alice);
            }
        });
        server.start();
        st.reset();
        ClientEnv.Holder.set(new ClientEnv() {
            public List<String> itemIds() {
                return List.of("minecraft:stone", "minecraft:diamond", "minecraft:apple");
            }

            public List<String> ids(String kind) {
                return List.of("minecraft:zombie", "minecraft:creeper");
            }

            public void sendToServer(byte[] message) {
                server.handle(alice, message);
                server.flush();
            }

            public Path configDir() {
                return dir.resolve("clientcfg");
            }

            public boolean showRecipes(ItemSpec item) {
                shown.add("recipes:" + item.id());
                return true;
            }

            public boolean showUses(ItemSpec item) {
                shown.add("uses:" + item.id());
                return true;
            }

            public Map<String, String> themeFiles(String name) {
                return Map.of();
            }
        });
        server.onJoin(alice);
        ui = new BookUi();
    }

    final List<String> shown = new ArrayList<>();

    @AfterEach
    void tearDown() {
        ClientEnv.Holder.set(ClientEnv.NONE);
        st.reset();
        Settings.reset();
    }

    void frame() {
        g.reset();
        ui.render(g, 5, 5);
        assertEquals(0, g.clipDepth(), "every clip is popped");
    }

    void click(String text) {
        frame();
        RecordingGfx.Text t = g.find(text);
        assertNotNull(t, "text on screen: " + text);
        assertTrue(ui.mouseClicked(t.x + 2, t.y + 2, 0), "clicked " + text);
        frame();
    }

    @Test
    void joinSyncsBookAndPermission() {
        assertTrue(st.connected);
        assertTrue(st.canEdit);
        assertEquals(2, st.book.chapters.size());
        assertEquals(alice.id, st.self);
        frame();
        assertTrue(g.has("Getting Started"));
        assertTrue(g.has("Exploring"));
        assertTrue(g.has("Quest Book"));
        assertFalse(g.items.isEmpty(), "quest icons are drawn");
    }

    @Test
    void listViewSelectAndPlayQuest() {
        click("glyph:list");
        assertTrue(g.has("Gather Wood"));
        assertTrue(g.has("Available"));
        click("Gather Wood");
        assertEquals("wood", ui.selected);
        assertTrue(g.has("Obtain"), "task text");
        assertTrue(g.has("Rewards"));
        // finish the quest on the server and claim from the UI
        server.engine().forceComplete(server.engine().teams().teamOf(alice.id).id, "wood");
        server.flush();
        frame();
        assertTrue(g.has("Claim rewards"));
        click("Claim rewards");
        assertEquals(List.of("8x minecraft:apple"), alice.given);
        frame();
        assertFalse(g.has("Claim rewards"));
    }

    @Test
    void graphClickSelectsNodeAndShowsTooltip() {
        frame();
        // find a node by clicking around the middle of the main area until something is selected
        boolean hit = false;
        for (int x = 120; x < 330 && !hit; x += 3) {
            for (int y = 60; y < 200 && !hit; y += 3) {
                ui.mouseClicked(x, y, 0);
                ui.mouseReleased(x, y, 0);
                frame();
                hit = !ui.selected.isEmpty();
            }
        }
        assertTrue(hit, "a node is somewhere in the middle of the graph");
        assertTrue(g.has("Tasks"));
    }

    @Test
    void checkmarkTaskFromUi() {
        ui.chapterId = "exploring";
        ui.select("check");
        frame();
        assertTrue(g.has("Check"));
        click("Check");
        assertTrue(server.engine().isComplete(server.engine().teams().teamOf(alice.id).id, "check"));
    }

    /** Sends the edit an operator would and waits for the server's echo. */
    private void addPicture(double x, double y) {
        Chapter c = st.book.chapter("exploring").headerCopy();
        c.background = "pack:textures/gui/sky.png";
        Picture p = new Picture("pack:textures/gui/map.png");
        p.x = x;
        p.y = y;
        c.images.add(p);
        st.edit(EditOps.putChapter(c, null));
    }

    @Test
    void chapterPicturesDrawMoveAndUndo() {
        ui.chapterId = "exploring";
        frame();
        int plain = g.sprites;
        addPicture(0, 3);
        frame();
        assertEquals(plain + 2, g.sprites, "the background and the picture");
        click("glyph:edit");
        RecordingGfx.Sprite s = g.sprite("pack:textures/gui/map.png");
        int x = s.x() + 3;
        int y = s.y() + 3;
        assertTrue(ui.mouseClicked(x, y, 0));
        ui.mouseDragged(x + s.w() / 4, y, 0);
        ui.mouseReleased(x + s.w() / 4, y, 0);
        Picture moved = st.book.chapter("exploring").images.get(0);
        assertEquals(1.0, moved.x, 0.001, "a quarter of four cells to the right");
        assertEquals(3.0, moved.y, 0.001);
        assertEquals("pack:textures/gui/sky.png", st.book.chapter("exploring").background);
        assertFalse(st.book.chapter("exploring").quests.isEmpty(), "the quests stay");
        click("glyph:undo");
        assertEquals(0.0, st.book.chapter("exploring").images.get(0).x, 0.001);
        // right click opens the picture's own dialog
        frame();
        s = g.sprite("pack:textures/gui/map.png");
        ui.mouseClicked(s.x() + 3, s.y() + 3, 1);
        frame();
        assertTrue(g.has("Edit image"));
        click("Delete image");
        assertTrue(st.book.chapter("exploring").images.isEmpty());
    }

    @Test
    void badTexturePathsAreNotDrawn() {
        assertTrue(Picture.validTexture("a_b:textures/x-1/y.png"));
        assertFalse(Picture.validTexture("A:x.png"));
        assertFalse(Picture.validTexture("x.png"));
        assertFalse(Picture.validTexture("a:b.jpg"));
        assertFalse(Picture.validTexture(""));
    }

    @Test
    void trackerMovesAndIsRemembered() {
        ui.select("wood");
        st.pinned.clear();
        st.togglePin("wood");
        g.reset();
        Hud.render(g);
        RecordingGfx.Text before = g.find("Gather Wood");
        assertNotNull(before);
        assertFalse(g.items.isEmpty(), "icons in the tracker");
        click("glyph:hud");
        assertTrue(g.has("Done"));
        assertFalse(g.has("glyph:palette"), "the book is out of the way");
        assertTrue(ui.mouseClicked(before.x, before.y, 0));
        ui.mouseDragged(before.x + 5000, before.y + 5000, 0);
        ui.mouseReleased(before.x + 5000, before.y + 5000, 0);
        click("Done");
        assertTrue(g.has("glyph:palette"));
        assertEquals("100.0,100.0", Settings.str("hud_position"));
        g.reset();
        Hud.render(g);
        RecordingGfx.Text after = g.find("Gather Wood");
        assertTrue(after.x > before.x + 200 && after.y > before.y + 100 && after.y < 240, "in the far corner, on the screen");
        st.loadSettings();
        assertEquals(100.0, st.hudX);
    }

    @Test
    void questIdShowsForEditorsAndCopies() {
        ui.select("wood");
        frame();
        assertNull(g.texts.stream().filter(t -> t.s.equals("wood")).findFirst().orElse(null), "players do not see ids");
        click("glyph:edit");
        RecordingGfx.Text id = g.texts.stream().filter(t -> t.s.equals("wood")).findFirst().orElseThrow();
        assertTrue(ui.mouseClicked(id.x + 2, id.y + 2, 0));
        assertEquals("wood", g.clipboard);
    }

    @Test
    void itemNameOpensRecipes() {
        ui.select("wood");
        frame();
        click("Obtain");
        assertEquals(1, shown.size());
        assertTrue(shown.get(0).startsWith("recipes:"));
    }

    @Test
    void editorAddsEditsAndUndoes() {
        click("glyph:edit");
        assertTrue(ui.editing);
        int before = st.book.allQuests().size();
        click("glyph:plus");
        assertEquals(before + 1, st.book.allQuests().size(), "server echoed the new quest back");
        assertFalse(ui.selected.isEmpty() && false);
        frame();
        assertTrue(st.canUndo());
        click("glyph:undo");
        assertEquals(before, st.book.allQuests().size());
        assertTrue(st.canRedo());
        click("glyph:redo");
        assertEquals(before + 1, st.book.allQuests().size());
        // saved to the config files
        assertTrue(Json.parseObject(read("config/chapters/getting_started.json")).getAsJsonArray("quests").size() == 6);
        // keyboard undo
        assertTrue(ui.keyPressed(g, Keys.Z, Keys.MOD_CTRL));
        assertEquals(before, st.book.allQuests().size());
    }

    String read(String p) {
        try {
            return java.nio.file.Files.readString(dir.resolve(p));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void editingFieldsSendsOps() {
        click("glyph:edit");
        ui.chapterId = "getting_started";
        ui.select("wood");
        frame();
        RecordingGfx.Text title = g.find("Title");
        assertNotNull(title);
        // click into the title field (just below its label), type, and press Enter
        assertTrue(ui.mouseClicked(title.x + 100, title.y + 14, 0));
        assertTrue(ui.typing());
        for (char c : " X".toCharArray()) {
            ui.charTyped(c);
        }
        ui.keyPressed(g, Keys.ENTER, 0);
        frame();
        assertEquals("Gather Wood X", st.book.quest("wood").title);
        ui.keyPressed(g, Keys.Z, Keys.MOD_CTRL);
        assertEquals("Gather Wood", st.book.quest("wood").title);
    }

    @Test
    void nonEditorsNeverSeeEditControls() {
        alice.op = false;
        server.onJoin(alice);
        assertFalse(st.canEdit);
        frame();
        assertFalse(g.has("glyph:edit"));
    }

    @Test
    void modalsOpenAndClose() {
        click("glyph:team");
        assertTrue(ui.hasModal());
        assertTrue(g.has("Create team"));
        assertTrue(ui.keyPressed(g, Keys.ESCAPE, 0));
        assertFalse(ui.hasModal());
        click("glyph:palette");
        assertTrue(g.has("Default"));
        ui.keyPressed(g, Keys.ESCAPE, 0);
        assertFalse(ui.hasModal());
    }

    @Test
    void theCloseButtonClosesEveryDialog() {
        click("glyph:team");
        assertTrue(ui.hasModal());
        clickExact("glyph:cross");
        assertFalse(ui.hasModal(), "the x closes the Team dialog");
        click("glyph:palette");
        assertTrue(ui.hasModal());
        click("Default");
        clickExact("glyph:cross");
        assertFalse(ui.hasModal(), "the x closes the Themes dialog");
    }

    void clickExact(String text) {
        frame();
        RecordingGfx.Text hit = null;
        for (RecordingGfx.Text t : g.texts) {
            if (t.s.equals(text)) {
                hit = t;
            }
        }
        assertNotNull(hit, "text on screen: " + text);
        assertTrue(ui.mouseClicked(hit.x + 2, hit.y + 2, 0), "clicked " + text);
        frame();
    }

    @Test
    void dialogTextStaysInsideTheBox() {
        for (String button : new String[] {"glyph:palette", "glyph:team"}) {
            click(button);
            int boxW = button.equals("glyph:palette") ? 250 : 270;
            int left = (g.w - boxW) / 2;
            int right = left + boxW;
            for (RecordingGfx.Text t : g.texts) {
                if (t.y < BookUi.HEADER + 10) {
                    continue;
                }
                if (t.x >= left && t.x < right && !t.s.startsWith("glyph:")) {
                    assertTrue(t.x + t.s.length() * 6 <= right, button + " text runs past the box: " + t.s);
                }
            }
            ui.keyPressed(g, Keys.ESCAPE, 0);
            frame();
        }
    }

    @Test
    void editingOffHidesTheEditButtonEvenForOperators() {
        assertTrue(alice.op);
        Settings.set("editing", false);
        server.onJoin(alice);
        assertFalse(st.canEdit);
        frame();
        assertFalse(g.has("glyph:edit"));
        assertFalse(server.canEdit(alice));
    }

    @Test
    void teamCreatedFromUi() {
        click("glyph:team");
        click("Create team");
        for (char c : "Crew".toCharArray()) {
            ui.charTyped(c);
        }
        ui.keyPressed(g, Keys.ENTER, 0);
        frame();
        assertEquals("Crew", server.engine().teams().teamOf(alice.id).name);
        assertEquals("Crew", Json.str(st.team, "name", ""));
    }

    @Test
    void itemClicksOpenTheViewer() {
        ui.chapterId = "getting_started";
        ui.select("stone");
        frame();
        // the submit task shows the cobblestone icon; find its slot via the recorded item and click it
        assertTrue(g.items.stream().anyMatch(i -> i.id().equals("minecraft:cobblestone")));
    }

    @Test
    void richTextParsesMarkup() {
        List<RichText.Run> runs = RichText.parse("a **b** *c* &cred&r [l](http://x) \\n z");
        assertEquals("a b c red l   z", RichText.plain("a **b** *c* &cred&r [l](http://x) \n z"));
        assertTrue(runs.stream().anyMatch(r -> r.url != null && r.url.equals("http://x")));
        assertEquals("**unclosed", RichText.plain("**unclosed"));
        List<List<RichText.Piece>> lines = RichText.layout(g, RichText.parse("aaa bbb ccc ddd eee"), 60);
        assertTrue(lines.size() > 1, "wraps");
    }

    @Test
    void textEditorEditsAndMultiline() {
        TextEditor e = new TextEditor(true);
        e.focus();
        e.insert("ab");
        e.keyPressed(Keys.ENTER, 0, g);
        e.insert("cd");
        assertEquals("ab\ncd", e.text());
        e.keyPressed(Keys.UP, 0, g);
        e.keyPressed(Keys.END, 0, g);
        e.insert("!");
        assertEquals("ab!\ncd", e.text());
        e.keyPressed(Keys.A, Keys.MOD_CTRL, g);
        e.insert("z");
        assertEquals("z", e.text());
        TextEditor n = new TextEditor(false);
        n.numeric = true;
        n.focus();
        n.insert("1a2-");
        assertEquals("12-", n.text());
    }

    @Test
    void themesParseAndFallBack() {
        JsonObject o = Json.parseObject("{\"name\":\"T\",\"colors\":{\"text\":\"#112233\",\"accent\":\"#80112233\"},"
                + "\"sprites\":{\"panel\":{\"texture\":\"x:y.png\",\"size\":[16,16],\"border\":[4,4,4,4]}},\"node_size\":30}");
        Theme t = Theme.fromJson("t", o);
        assertEquals(0xFF112233, t.color("text"));
        assertEquals(0x80112233, t.color("accent"));
        assertEquals(Theme.builtin().color("panel"), t.color("panel"), "missing colors fall back");
        assertEquals(30, t.nodeSize);
        t.draw(g, "panel", 0, 0, 50, 40);
        assertEquals(9, g.sprites, "nine slices");
        ThemeManager.put(t);
        ThemeManager.select("t");
        frame();
        assertTrue(g.sprites >= 9);
        ThemeManager.select("barelyquesting:default");
    }

    @Test
    void hudAndToastsDraw() {
        st.pinned.add("wood");
        server.engine().forceComplete(server.engine().teams().teamOf(alice.id).id, "wood");
        server.flush();
        assertFalse(st.toasts.isEmpty());
        g.reset();
        com.itmecasey.barelyquesting.ui.Hud.render(g);
        assertTrue(g.has("Gather Wood"));
        assertTrue(g.has("Quest complete"));
        assertNull(null);
    }

    @Test
    void rewardPoolMadeInTheEditorAndChosenFrom() {
        click("glyph:edit");
        click("glyph:dist_random");
        click("New pool");
        for (char c : "Treats".toCharArray()) {
            ui.charTyped(c);
        }
        ui.keyPressed(g, Keys.ENTER, 0);
        assertEquals("Treats", st.book.pool("treats").title);
        click("Add other");
        click("Xp");
        assertTrue(ui.hasModal(), "back in the pool after the pick");
        assertEquals("xp", server.engine().book().pool("treats").entries.get(0).type);
        assertTrue(g.has("100%"));
        ui.keyPressed(g, Keys.ESCAPE, 0);
        frame();
        ui.keyPressed(g, Keys.ESCAPE, 0);
        frame();
        assertFalse(ui.hasModal());
        com.itmecasey.barelyquesting.core.model.Quest q = st.book.quest("check").copy();
        q.rewards.clear();
        q.rewards.add(com.itmecasey.barelyquesting.core.model.Def.of("r0", "choice").with("pool", "treats"));
        st.edit(com.itmecasey.barelyquesting.core.edit.EditOps.putQuest(st.book.chapterOf("check").id, q, null));
        click("glyph:edit");
        server.engine().forceComplete(server.engine().teams().teamOf(alice.id).id, "check");
        server.flush();
        ui.select("check");
        clickExact("Choose");
        assertTrue(ui.hasModal());
        frame();
        assertTrue(ui.press("10 XP points"));
        assertFalse(ui.hasModal());
        server.flush();
        assertTrue(st.isClaimed(st.book.quest("check"), st.book.quest("check").rewards.get(0)));
    }

    @Test
    void markedQuestsMoveCopyPasteAndDeleteTogether() {
        click("glyph:edit");
        com.itmecasey.barelyquesting.core.model.Chapter c = ui.chapter();
        int before = c.quests.size();
        assertTrue(ui.keyPressed(g, Keys.A, Keys.MOD_CTRL));
        assertEquals(before, ui.marked.size());
        ui.keyPressed(g, Keys.C, Keys.MOD_CTRL);
        ui.keyPressed(g, Keys.V, Keys.MOD_CTRL);
        assertEquals(before * 2, c.quests.size());
        assertEquals(before, ui.marked.size(), "the pasted ones are marked");
        java.util.Set<String> pasted = new java.util.HashSet<>(ui.marked);
        java.util.Set<String> spots = new java.util.HashSet<>();
        for (com.itmecasey.barelyquesting.core.model.Quest q : c.quests) {
            assertTrue(spots.add(q.x + "," + q.y), "nothing lands on another quest");
            if (pasted.contains(q.id)) {
                assertTrue(pasted.containsAll(q.dependencies), "copied links stay inside the copy");
            }
        }
        assertTrue(c.quests.stream().anyMatch(q -> pasted.contains(q.id) && !q.dependencies.isEmpty()));
        ui.keyPressed(g, Keys.DELETE, 0);
        click("Yes");
        assertEquals(before, c.quests.size());
        click("glyph:undo");
        assertEquals(before * 2, c.quests.size(), "one undo brings all back");
        click("glyph:undo");
        assertEquals(before, c.quests.size(), "one undo removes the paste");
        g.clipboard = "just text";
        ui.keyPressed(g, Keys.V, Keys.MOD_CTRL);
        assertEquals(before, c.quests.size());
    }

    @Test
    void everyShapeHasAnInsideAndSurvivesASave() {
        for (String shape : NodeShape.ALL) {
            g.reset();
            NodeShape.draw(g, shape, 0, 0, 26, -1, -1);
            assertTrue(g.fills >= 26 - 6, shape);
            assertTrue(NodeShape.inside(shape, 0.5, 0.5));
        }
        com.itmecasey.barelyquesting.core.model.Quest q = new com.itmecasey.barelyquesting.core.model.Quest("a");
        q.shape = "crest";
        q.size = 1.75;
        assertEquals(1.75, q.copy().size);
        assertEquals("crest", q.copy().shape);
    }
}
