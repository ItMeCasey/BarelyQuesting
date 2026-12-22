package com.itmecasey.barelyquesting.forge;

import com.itmecasey.barelyquesting.compat.QuestClientSetup;
import com.itmecasey.barelyquesting.compat.QuestSetup;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

/** Forge entry point (and NeoForge, which keeps the Forge packages on 1.20.1); {@link QuestSetup} registers everything through Barely Core. */
@Mod("barelyquesting")
public final class ForgeBarelyQuesting {
    public ForgeBarelyQuesting() {
        QuestSetup.init("barelyquesting-common.toml");
        if (FMLEnvironment.dist.isClient()) {
            QuestClientSetup.init();
        }
    }
}
