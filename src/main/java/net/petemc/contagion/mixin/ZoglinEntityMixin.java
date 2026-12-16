package net.petemc.contagion.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.hoglin.HoglinBase;
import net.minecraft.world.entity.player.Player;
import net.petemc.contagion.infection.InfectionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Zoglin.class)
public abstract class ZoglinEntityMixin {
    /** Replaces the rest of vanilla doHurtTarget (after the attack sound) to know whether the hit landed. */
    @Inject(method = "doHurtTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/monster/Zoglin;makeSound(Lnet/minecraft/sounds/SoundEvent;)V", shift = At.Shift.AFTER), cancellable = true)
    public void doHurtTarget(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
        boolean hit = HoglinBase.hurtAndThrowTarget(level, (LivingEntity) (Object) this, (LivingEntity) target);
        if (hit && target instanceof Player player) {
            InfectionHelper.tryInfectPlayer(player);
        }
        cir.setReturnValue(hit);
    }
}
