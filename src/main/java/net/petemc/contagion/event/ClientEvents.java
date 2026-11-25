package net.petemc.contagion.event;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.client.ProtectionHudOverlay;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.infection.InfectionHelper;
import org.jetbrains.annotations.NotNull;

@EventBusSubscriber(value = Dist.CLIENT, modid = Contagion.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class ClientEvents {
    @SubscribeEvent
    public static void registerGuiOverlays(RenderGuiEvent.Pre event) {
        ProtectionHudOverlay.HUD_INSTANCE.render(event.getGuiGraphics(), event.getPartialTick());
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ProtectionHudOverlay.reset();
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        // the client ticks other players too, only the own one matters for the HUD
        if (event.getEntity().level().isClientSide() && mc.player != null && event.getEntity() == mc.player) {
            ProtectionHudOverlay.infectionProtection = getEffectiveInfectProtection(mc.player);
        }
    }

    private static int getEffectiveInfectProtection(@NotNull Player clientPlayerEntity) {
        if (clientPlayerEntity.hasEffect(ContagionEffects.IMMUNITY)) {
            return 100;
        }
        return InfectionHelper.protection(ProtectionHudOverlay.receivedBaseInfectionChance,
                ProtectionHudOverlay.receivedMinimumInfectionChance,
                ProtectionHudOverlay.receivedArmorLowersInfectionChance,
                clientPlayerEntity.getArmorValue());
    }
}
