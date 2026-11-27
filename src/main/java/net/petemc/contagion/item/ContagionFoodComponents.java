package net.petemc.contagion.item;

import net.minecraft.component.type.FoodComponent;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.mixin.FoodEffectEntryAccessor;
import net.petemc.contagion.mixin.StatusEffectInstanceAccessor;

public class ContagionFoodComponents {
    public static final FoodComponent CONTAGIOUS_FLESH = new FoodComponent.Builder().nutrition(4).saturationModifier(0.1f)
            .statusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, MainConfig.getInfectionDuration() * 20), 1.0f)
            .statusEffect(new StatusEffectInstance(StatusEffects.HUNGER, 600, 0), 0.6f).build();
    public static final FoodComponent HEAT_TREATED_FLESH = new FoodComponent.Builder().nutrition(4).saturationModifier(0.3f).build();
    public static final FoodComponent GOLD_STREAKED_FLESH = new FoodComponent.Builder().nutrition(6).saturationModifier(1.0f)
            .statusEffect(new StatusEffectInstance(ContagionEffects.RESET_INFECTION, 1), 1.0f).alwaysEdible().build();

    /** Sets the infection duration of contagious flesh (every bite copies this effect). Called when the config is saved. */
    public static void setInfectionDuration(int seconds) {
        for (FoodComponent.StatusEffectEntry entry : CONTAGIOUS_FLESH.effects()) {
            StatusEffectInstance effect = ((FoodEffectEntryAccessor) (Object) entry).contagion$getEffect();
            if (effect.getEffectType() == ContagionEffects.INFECTION) {
                ((StatusEffectInstanceAccessor) effect).contagion$setDuration(seconds * 20);
            }
        }
    }
}
