package net.petemc.contagion.mixin;

import net.minecraft.entity.effect.StatusEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(StatusEffectInstance.class)
public interface StatusEffectInstanceAccessor {
    /** StatusEffectInstance.upgrade() can only make an effect longer, this sets the duration directly. */
    @Accessor("duration")
    void contagion$setDuration(int duration);
}
