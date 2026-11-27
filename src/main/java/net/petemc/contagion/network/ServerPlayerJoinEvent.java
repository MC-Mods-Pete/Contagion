package net.petemc.contagion.network;

import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;

public class ServerPlayerJoinEvent {
    public static void registerEvent() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ContagionNetworkMessages.sendHudInfo(handler.getPlayer()));
    }
}
