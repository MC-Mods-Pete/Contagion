package net.petemc.contagion.network;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.petemc.contagion.config.MainConfig;

public class ContagionNetworkMessages {
    /** Sends the values the HUD needs to compute the infection protection. */
    public static void sendHudInfo(ServerPlayer player) {
        ServerPlayNetworking.send(player, hudInfo());
    }

    /** Sends the HUD values to all players of the server, e.g. after the config was changed. */
    public static void sendHudInfoToAllPlayers(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendHudInfo(player);
        }
    }

    private static NetworkPayloads.hudDataPayload hudInfo() {
        return new NetworkPayloads.hudDataPayload(MainConfig.getBaseInfectionChance(),
                MainConfig.getMinimumInfectionChance(), MainConfig.isArmorLowersInfectionChance());
    }
}
