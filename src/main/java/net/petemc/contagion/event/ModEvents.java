package net.petemc.contagion.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingUseTotemEvent;
import net.minecraftforge.event.entity.living.MobEffectEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.casts.InfectedEntity;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.damage_type.ContagionDamageSources;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.effect.ContagionInfectionEffect;
import net.petemc.contagion.network.ContagionNetworkMessages;

public class ModEvents {
    @Mod.EventBusSubscriber(modid = Contagion.MOD_ID)
    public static class ForgeEvents {
        @SubscribeEvent
        public static void onPlayerJoinWorld(EntityJoinLevelEvent event) {
            if(!event.getLevel().isClientSide()) {
                if(event.getEntity() instanceof ServerPlayer player) {
                    ContagionNetworkMessages.sendHudInfo(player);
                }
            }
        }

        /**
         * When the INFECTION effect is removed (e.g. via /effect clear, cure, immunity),
         * reset the internal infection state. This ensures that the init block in
         * ContagionInfectionEffect.applyEffectTick runs correctly on the next /effect give
         * and picks up the new duration instead of continuing with the old MainConfig value.
         */
        /**
         * An entity that is already infected cannot get the infection effect again (e.g. by eating Contagious Flesh):
         * vanilla would only make the shown effect longer while the infection timer keeps running.
         */
        @SubscribeEvent
        public static void onInfectionApplicable(MobEffectEvent.Applicable event) {
            if (event.getEffectInstance().getEffect() == ContagionEffects.INFECTION.get()
                    && event.getEntity().hasEffect(ContagionEffects.INFECTION.get())) {
                event.setResult(Event.Result.DENY);
            }
        }

        @SubscribeEvent
        public static void onInfectionEffectRemoved(MobEffectEvent.Remove event) {
            if (event.getEffect() instanceof ContagionInfectionEffect) {
                LivingEntity entity = event.getEntity();
                ContagionInfectionEffect.resetValues(entity);
            }
        }

        /**
         * A totem against the death by infection: with totemPreventsDyingFromInfection off it is not used,
         * otherwise the entity survives and the died-from-infection flag set before the hit is cleared again.
         * LOWEST, so no other mod cancels the totem after this (cancelled events are not received).
         */
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public static void onTotemUsed(LivingUseTotemEvent event) {
            if (event.getSource() != ContagionDamageSources.INFECTION) return;
            if (!MainConfig.isTotemPreventsDyingFromInfection()) {
                event.setCanceled(true);
            } else if (event.getEntity() instanceof InfectedEntity infectedEntity) {
                infectedEntity.contagion_setPlayerDiedFromInfection(false);
            }
        }
    }
}
