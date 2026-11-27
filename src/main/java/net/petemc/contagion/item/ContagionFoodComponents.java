package net.petemc.contagion.item;

import com.mojang.datafixers.util.Pair;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.FoodComponent;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.mixin.StatusEffectInstanceAccessor;

public class ContagionFoodComponents {
    public static final FoodComponent CONTAGIOUS_FLESH = new FoodComponent.Builder().hunger(4).saturationModifier(0.1f)
            .statusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, MainConfig.getInfectionDuration() * 20), 1.0f)
            .statusEffect(new StatusEffectInstance(StatusEffects.HUNGER, 600, 0), 0.6f).meat().build();
    public static final FoodComponent HEAT_TREATED_FLESH = new FoodComponent.Builder().hunger(4).saturationModifier(0.3f).meat().build();
    public static final FoodComponent GOLD_STREAKED_FLESH = new FoodComponent.Builder().hunger(6).saturationModifier(1.0f)
            .statusEffect(new StatusEffectInstance(ContagionEffects.RESET_INFECTION, 1), 1.0f).alwaysEdible().build();

    /** Sets the infection duration of contagious flesh (every bite copies this effect). Called when the config is saved. */
    public static void setInfectionDuration(int seconds) {
        for (Pair<StatusEffectInstance, Float> effect : CONTAGIOUS_FLESH.getStatusEffects()) {
            if (effect.getFirst().getEffectType() == ContagionEffects.INFECTION) {
                ((StatusEffectInstanceAccessor) effect.getFirst()).contagion$setDuration(seconds * 20);
            }
        }
    }
}
