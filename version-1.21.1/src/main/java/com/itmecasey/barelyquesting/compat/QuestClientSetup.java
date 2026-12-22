package com.itmecasey.barelyquesting.compat;

import com.itmecasey.barelycore.api.client.BarelyCoreClient;

/** What the mod registers on the client only; a dedicated server never loads this class. */
public final class QuestClientSetup {
    private QuestClientSetup() {
    }

    public static void init() {
        Mc.toServer = QuestSetup::sendToServer;
        ClientHooks.init();
        BarelyCoreClient.keyMapping(ClientHooks.openKey(), client -> ClientHooks.openPressed());
        BarelyCoreClient.hudLayer(Mc.id("barelyquesting", "hud"), (canvas, partialTick) -> ClientHooks.hud(canvas.raw()));
        BarelyCoreClient.resourceReload(ClientHooks::resourcesReloaded);
        BarelyCoreClient.tick(client -> ClientHooks.clientTick());
        BarelyCoreClient.clientJoin(ClientHooks::loggedIn);
        BarelyCoreClient.clientLeave(ClientHooks::loggedOut);
        BarelyCoreClient.configScreen("barelyquesting");
    }
}
