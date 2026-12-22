package com.itmecasey.barelyquesting.dev;

import com.itmecasey.barelyquesting.compat.ClientHooks;
import com.itmecasey.barelyquesting.compat.McGui;
import com.itmecasey.barelyquesting.core.Json;
import com.itmecasey.barelyquesting.core.edit.EditOps;
import com.itmecasey.barelyquesting.core.model.Chapter;
import com.itmecasey.barelyquesting.core.model.Quest;
import com.itmecasey.barelyquesting.core.model.RewardPool;
import com.itmecasey.barelyquesting.ui.ClientState;
import com.itmecasey.barelyquesting.ui.PoolModals;

/** Pictures of quest shapes, reward pools, repeat rules, delivery tasks and the delivery box. */
final class TourNew {
    private TourNew() {
    }

    private static void quest(ClientState st, String json) {
        st.edit(EditOps.putQuest("shapes", Quest.fromJson(Json.parseObject(json.replace('\'', '"'))), null));
    }

    static void run(ClientState st) throws Exception {
        Tour.onClient(() -> {
            Chapter c = new Chapter("shapes");
            c.title = "Workshop";
            c.lines = "curved";
            st.edit(EditOps.putChapter(c, null));
            st.edit(EditOps.putPool(RewardPool.fromJson(Json.parseObject(("{'id':'supplies','title':'Supplies','entries':["
                    + "{'type':'item','item':'16x minecraft:torch','weight':5},{'type':'item','item':'4x minecraft:iron_ingot','weight':3},"
                    + "{'type':'item','item':'minecraft:diamond','weight':1},{'type':'xp','amount':30,'weight':2}]}").replace('\'', '"'))), null));
            String[] shapes = {"tile", "plaque", "ticket", "crest", "banner", "burst"};
            String[] icons = {"minecraft:oak_log", "minecraft:bookshelf", "minecraft:paper", "minecraft:shield", "minecraft:compass", "minecraft:nether_star"};
            for (int i = 0; i < shapes.length; i++) {
                quest(st, "{'id':'s" + i + "','title':'" + shapes[i] + "','icon':'" + icons[i] + "','x':" + (i % 3) * 3 + ",'y':" + (i / 3) * 3
                        + ",'shape':'" + shapes[i] + "'" + (i == 5 ? ",'size':1.75" : "") + (i > 0 ? ",'dependencies':['s" + (i - 1) + "']" : "")
                        + ",'tasks':[{'id':'t0','type':'checkmark'}]}");
            }
            quest(st, "{'id':'power','title':'Fill the Tank','icon':'barelyquesting:delivery_box','x':-3,'y':1.5,'shape':'crest','size':1.5,'repeat':true,'repeat_after':86400,"
                    + "'description':'Hand it in at a delivery box.',"
                    + "'tasks':[{'id':'a','type':'fluid','fluid':'minecraft:water','amount':8000},{'id':'b','type':'energy','amount':50000},{'id':'c','type':'item','item':'32x minecraft:cobblestone','consume':true}],"
                    + "'rewards':[{'id':'r0','type':'choice','pool':'supplies'},{'id':'r1','type':'random','pool':'supplies','draws':2}]}");
        });
        Thread.sleep(700);
        Tour.onClient(() -> Tour.ui().openOn("power"));
        Thread.sleep(900);
        Tour.shot("new_quest");
        Tour.onClient(() -> {
            Quest q = st.book.quest("power");
            Tour.ui().open(new PoolModals.Contents(q, q.rewards.get(0)));
        });
        Thread.sleep(600);
        Tour.shot("new_choose_reward");
        Tour.onClient(() -> Tour.ui().closeModal());
        Tour.press("Edit");
        Tour.shot("new_edit");
        Tour.press("Reward pools");
        Tour.shot("new_pools");
        Tour.press("Supplies (4)");
        Tour.shot("new_pool_edit");
        Tour.onClient(() -> Tour.ui().closeModal());
        Thread.sleep(300);
        Tour.onClient(() -> {
            Tour.ui().closeModal();
            Tour.ui().select("");
            Tour.ui().marked.add("s1");
            Tour.ui().marked.add("s2");
            Tour.ui().marked.add("s4");
        });
        Thread.sleep(500);
        Tour.shot("new_marked");
        Tour.press("Edit");

        // the delivery box from four sides, and in the hand
        Tour.onClient(() -> McGui.setScreen(null));
        Tour.command("tp @p 0.5 -59 -3.2 0 28");
        Tour.command("item replace entity @p weapon.mainhand with barelyquesting:delivery_box");
        String[] facing = {"north", "east", "south", "west"};
        for (int i = 0; i < 4; i++) {
            Tour.command("setblock " + (3 - i * 2) + " -60 0 barelyquesting:delivery_box[facing=" + facing[i] + "]");
        }
        Thread.sleep(1800);
        Tour.shot("box_row");
        Tour.command("tp @p 3.5 -60 -1.4 0 32");
        Thread.sleep(1200);
        Tour.shot("box_front");
        for (int i = 0; i < 4; i++) {
            Tour.command("setblock " + (3 - i * 2) + " -60 0 air");
        }
        Tour.command("clear @p");
        Tour.onClient(() -> {
            st.edit(EditOps.removeChapter("shapes"));
            st.edit(EditOps.removePool("supplies"));
            ClientHooks.openBook(null);
        });
        Thread.sleep(1200);
    }
}
