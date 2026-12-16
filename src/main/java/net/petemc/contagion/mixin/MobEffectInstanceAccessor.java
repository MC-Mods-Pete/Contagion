package net.petemc.contagion.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(MobEffectInstance.class)
public interface MobEffectInstanceAccessor {
    /** MobEffectInstance.update() can only make an effect longer, this sets the duration directly. */
    @Accessor("duration")
    void contagion$setDuration(int duration);
}
