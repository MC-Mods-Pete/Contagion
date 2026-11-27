package net.petemc.contagion.mixin;

import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(FoodComponent.StatusEffectEntry.class)
public interface FoodEffectEntryAccessor {
    /** StatusEffectEntry.effect() returns a copy, this is the stored instance that every bite copies. */
    @Accessor("effect")
    StatusEffectInstance contagion$getEffect();
}
