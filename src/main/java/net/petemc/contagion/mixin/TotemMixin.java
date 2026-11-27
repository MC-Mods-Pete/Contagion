package net.petemc.contagion.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.petemc.contagion.casts.InfectedEntity;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.damage_type.ContagionDamageTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A totem against the death by infection: with totemPreventsDyingFromInfection off it is not used,
 * otherwise the entity survives and the died-from-infection flag set before the hit is cleared again.
 */
@Mixin(LivingEntity.class)
public abstract class TotemMixin {
    @Inject(method = "tryUseTotem", at = @At("HEAD"), cancellable = true)
    private void contagion$noTotemAgainstInfection(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (source.isOf(ContagionDamageTypes.INFECTION) && !MainConfig.isTotemPreventsDyingFromInfection()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "tryUseTotem", at = @At("RETURN"))
    private void contagion$savedFromInfection(DamageSource source, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && source.isOf(ContagionDamageTypes.INFECTION) && (Object) this instanceof InfectedEntity infectedEntity) {
            infectedEntity.contagion_setPlayerDiedFromInfection(false);
        }
    }
}
