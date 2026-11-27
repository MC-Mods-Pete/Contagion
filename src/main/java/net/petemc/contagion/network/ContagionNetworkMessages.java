package net.petemc.contagion.network;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.petemc.contagion.config.MainConfig;

public class ContagionNetworkMessages {
    /** Sends the values the HUD needs to compute the infection protection. */
    public static void sendHudInfo(ServerPlayerEntity player) {
        ServerPlayNetworking.send(player, hudInfo());
    }

    /** Sends the HUD values to all players of the server, e.g. after the config was changed. */
    public static void sendHudInfoToAllPlayers(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            sendHudInfo(player);
        }
    }

    private static NetworkPayloads.hudDataPayload hudInfo() {
        return new NetworkPayloads.hudDataPayload(MainConfig.getBaseInfectionChance(),
                MainConfig.getMinimumInfectionChance(), MainConfig.isArmorLowersInfectionChance());
    }
}
