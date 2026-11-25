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
        if (event.getEntity().level().isClientSide()) {
            Minecraft mc = Minecraft.getInstance();
            assert mc.level != null;
            if (mc.level.isClientSide) {
                assert mc.player != null;
                ProtectionHudOverlay.infectionProtection = getEffectiveInfectProtection(mc.player);
                if (ProtectionHudOverlay.infectionProtection != ProtectionHudOverlay.cachedInfectionProtection) {
                    ProtectionHudOverlay.cachedInfectionProtection = ProtectionHudOverlay.infectionProtection;
                }
            }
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
