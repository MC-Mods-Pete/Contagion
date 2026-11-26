package net.petemc.contagion.item;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.mixin.MobEffectInstanceAccessor;

import static net.minecraft.world.item.component.Consumables.defaultFood;

public class ContagionConsumables {
    /** Infection of contagious flesh; every bite copies this instance, so its duration can be changed later. */
    private static final MobEffectInstance CONTAGIOUS_FLESH_INFECTION_EFFECT =
            new MobEffectInstance(ContagionEffects.INFECTION, MainConfig.getInfectionDuration() * 20, 0);

    public static final Consumable CONTAGIOUS_FLESH = defaultFood()
            .onConsume(new ApplyStatusEffectsConsumeEffect(CONTAGIOUS_FLESH_INFECTION_EFFECT, 1.0F))
            .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(MobEffects.HUNGER, 600), 0.6F))
            .build();
    public static final Consumable GOLD_STREAKED_FLESH = defaultFood()
            .onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(ContagionEffects.RESET_INFECTION, 1), 1.0F))
            .build();

    /** Sets the infection duration of contagious flesh. Called when the config is saved. */
    public static void setInfectionDuration(int seconds) {
        ((MobEffectInstanceAccessor) CONTAGIOUS_FLESH_INFECTION_EFFECT).contagion$setDuration(seconds * 20);
    }
}
