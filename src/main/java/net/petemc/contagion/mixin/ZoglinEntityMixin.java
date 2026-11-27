package net.petemc.contagion.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Hoglin;
import net.minecraft.entity.mob.ZoglinEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.petemc.contagion.infection.InfectionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ZoglinEntity.class)
public abstract class ZoglinEntityMixin {
    /** Replaces the rest of vanilla tryAttack (after the attack sound) to know whether the hit landed. */
    @Inject(method = "tryAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/mob/ZoglinEntity;playSound(Lnet/minecraft/sound/SoundEvent;FF)V", shift = At.Shift.AFTER), cancellable = true)
    public void tryAttack(Entity target, CallbackInfoReturnable<Boolean> cir) {
        boolean hit = Hoglin.tryAttack((LivingEntity) (Object) this, (LivingEntity) target);
        if (hit && target instanceof PlayerEntity player) {
            InfectionHelper.tryInfectPlayer(player);
        }
        cir.setReturnValue(hit);
    }
}
