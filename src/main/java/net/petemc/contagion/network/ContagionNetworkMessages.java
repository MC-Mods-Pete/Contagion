package net.petemc.contagion.network;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.petemc.contagion.config.MainConfig;

public class ContagionNetworkMessages {
    /** Sends the values the HUD needs to compute the infection protection. */
    public static void sendHudInfo(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, hudInfo());
    }

    /**
     * Sends the HUD values to all players, e.g. after the server config was reloaded.
     * Config reloads come from the file watcher thread, so this runs on the server thread.
     * Without a running server (a client that got the server config synced) it does nothing.
     */
    public static void sendHudInfoToAllPlayers() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        server.execute(() -> PacketDistributor.sendToAllPlayers(hudInfo()));
    }

    private static ProtectionHUDInfoNetworkPayload hudInfo() {
        return new ProtectionHUDInfoNetworkPayload(MainConfig.getBaseInfectionChance(), MainConfig.getMinimumInfectionChance(),
                MainConfig.isArmorLowersInfectionChance());
    }
}
