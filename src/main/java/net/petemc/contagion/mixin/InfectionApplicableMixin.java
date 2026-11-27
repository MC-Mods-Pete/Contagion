package net.petemc.contagion.mixin;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.petemc.contagion.effect.ContagionEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * An entity that is already infected cannot get the infection effect again (e.g. by eating Contagious Flesh):
 * vanilla would only make the shown effect longer while the infection timer keeps running.
 */
@Mixin(LivingEntity.class)
public abstract class InfectionApplicableMixin {
    @Inject(method = "canHaveStatusEffect", at = @At("HEAD"), cancellable = true)
    private void contagion$noSecondInfection(StatusEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (effect.getEffectType() == ContagionEffects.INFECTION && entity.hasStatusEffect(ContagionEffects.INFECTION)) {
            cir.setReturnValue(false);
        }
    }
}
