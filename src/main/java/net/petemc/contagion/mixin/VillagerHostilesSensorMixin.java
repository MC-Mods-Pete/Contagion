package net.petemc.contagion.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.sensing.VillagerHostilesSensor;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Villagers treat infectious entities (players, villagers, zombies with the Infectious effect) within 8 blocks
 * as hostile, so the vanilla sensor stores them as NEAREST_HOSTILE and the panic behaviour flees away from them.
 * Controlled by the config option "villagerFleeFromInfectiousEntities".
 */
@Mixin(VillagerHostilesSensor.class)
public class VillagerHostilesSensorMixin {
    @Unique
    private static final double CONTAGION_FLEE_DISTANCE_SQR = 8.0 * 8.0;

    @Inject(method = "isMatchingEntity", at = @At("HEAD"), cancellable = true)
    private void contagion$infectiousIsHostile(ServerLevel level, LivingEntity villager, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (MainConfig.isVillagerFleeFromInfectiousEntities()
                && target != villager
                && target.hasEffect(ContagionEffects.INFECTIOUS)
                && target.distanceToSqr(villager) <= CONTAGION_FLEE_DISTANCE_SQR) {
            cir.setReturnValue(true);
        }
    }
}
