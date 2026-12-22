package com.itmecasey.barelyquesting;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.itmecasey.barelyquesting.ui.ClientEnv;
import com.itmecasey.barelyquesting.ui.Tr;
import java.lang.reflect.Proxy;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TrTest {
    private static final Map<String, String> GERMAN = Map.of(
            "barelyquesting.ui.done", "Fertig",
            "barelyquesting.ui.copied_x_quests", "%s Quests kopiert",
            "barelyquesting.ui.claimed_x_rewards", "%s Belohnungen erhalten",
            "barelyquesting.ui.edit_failed", "Fehler",
            "pack.quest.first.title", "Der Anfang");
    private ClientEnv before;

    @BeforeEach
    void german() {
        before = ClientEnv.Holder.get();
        ClientEnv.Holder.set((ClientEnv) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {ClientEnv.class},
                (p, m, a) -> m.getName().equals("translate") ? GERMAN.get((String) a[0]) : m.invoke(ClientEnv.NONE, a)));
    }

    @AfterEach
    void restore() {
        ClientEnv.Holder.set(before);
    }

    @Test
    void translatesAndFillsIn() {
        assertEquals("Fertig", Tr.t("Done"));
        assertEquals("3 Quests kopiert", Tr.t("Copied %s quests", 3));
        assertEquals("Needs: Stone $1", Tr.t("Needs: %s", "Stone $1"));
        assertEquals("barelyquesting.ui.delete_x_question", Tr.key("Delete \"%s\"?"));
    }

    @Test
    void translatesServerLines() {
        assertEquals("4 Belohnungen erhalten", Tr.server("Claimed 4 rewards"));
        assertEquals("Fehler: no such quest", Tr.server("Edit failed: no such quest"));
        assertEquals("Something else 5", Tr.server("Something else 5"));
    }

    @Test
    void replacesKnownKeysInQuestText() {
        assertEquals("Der Anfang!", Tr.text("{pack.quest.first.title}!"));
        assertEquals("{pack.unknown} and {player}", Tr.text("{pack.unknown} and {player}"));
    }
}
