package net.petemc.contagion.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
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
    @Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
    private void contagion$noSecondInfection(MobEffectInstance effect, CallbackInfoReturnable<Boolean> cir) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (effect.is(ContagionEffects.INFECTION) && entity.hasEffect(ContagionEffects.INFECTION)) {
            cir.setReturnValue(false);
        }
    }
}
