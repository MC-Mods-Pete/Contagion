package net.petemc.contagion.network;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.server.ServerLifecycleHooks;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.network.packet.ProtectionHUDSyncS2CPacket;

public class ContagionNetworkMessages {
    private static SimpleChannel INSTANCE;

    private static int packetId = 0;
    private static int id() {
        return packetId++;
    }

    public static void register() {
        SimpleChannel net = NetworkRegistry.ChannelBuilder
                .named(new ResourceLocation(Contagion.MOD_ID, "messages"))
                .networkProtocolVersion(() -> "1.0")
                .clientAcceptedVersions(s -> true)
                .serverAcceptedVersions(s -> true)
                .simpleChannel();

        INSTANCE = net;

        net.messageBuilder(ProtectionHUDSyncS2CPacket.class, id(), NetworkDirection.PLAY_TO_CLIENT)
                .decoder(ProtectionHUDSyncS2CPacket::new)
                .encoder(ProtectionHUDSyncS2CPacket::toBytes)
                .consumerMainThread(ProtectionHUDSyncS2CPacket::handle)
                .add();
    }

    public static <MSG> void sendToServer(MSG message) {
        INSTANCE.sendToServer(message);
    }

    public static <MSG> void sendToPlayer(MSG message, ServerPlayer player) {
        INSTANCE.send(PacketDistributor.PLAYER.with(() -> player), message);
    }

    /** Sends the values the HUD needs to compute the infection protection. */
    public static void sendHudInfo(ServerPlayer player) {
        sendToPlayer(hudInfo(), player);
    }

    /**
     * Sends the HUD values to all players, e.g. after the server config was reloaded.
     * Config reloads come from the file watcher thread, so this runs on the server thread.
     */
    public static void sendHudInfoToAllPlayers() {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || INSTANCE == null) return;
        server.execute(() -> INSTANCE.send(PacketDistributor.ALL.noArg(), hudInfo()));
    }

    private static ProtectionHUDSyncS2CPacket hudInfo() {
        return new ProtectionHUDSyncS2CPacket(MainConfig.getBaseInfectionChance(), MainConfig.getMinimumInfectionChance(),
                MainConfig.isArmorLowersInfectionChance());
    }
}
