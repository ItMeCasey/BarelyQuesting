package com.itmecasey.barelyquesting.neoforge;

import com.itmecasey.barelyquesting.compat.QuestClientSetup;
import com.itmecasey.barelyquesting.compat.QuestSetup;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

/** NeoForge entry point; {@link QuestSetup} registers everything through Barely Core. */
@Mod("barelyquesting")
public final class NeoForgeBarelyQuesting {
    public NeoForgeBarelyQuesting() {
        QuestSetup.init("barelyquesting-startup.toml");
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            QuestClientSetup.init();
        }
    }
}
