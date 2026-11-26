package net.petemc.contagion.potion;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.mixin.MobEffectInstanceAccessor;

public class ContagionPotions {
    public static Holder<Potion> CURE_POTION;
    public static Holder<Potion> LONG_CURE_POTION;

    /**
     * Sets the duration of the immunity effect of both cure potions (long cure: three times as long).
     * Called when the config is saved (Mod Menu), works for shorter durations too.
     */
    public static void setImmunityDuration(int seconds) {
        setDuration(CURE_POTION.value(), seconds * 20);
        setDuration(LONG_CURE_POTION.value(), seconds * 20 * 3);
    }

    private static void setDuration(Potion potion, int ticks) {
        ((MobEffectInstanceAccessor) potion.getEffects().getFirst()).contagion$setDuration(ticks);
    }

    public static Holder<Potion> registerPotion(String name, MobEffectInstance mobEffectInstance) {
        return Registry.registerForHolder(BuiltInRegistries.POTION, Identifier.fromNamespaceAndPath(Contagion.MOD_ID, name), new Potion(name, mobEffectInstance));
    }

    public static void registerPotions() {
        CURE_POTION = registerPotion("cure_potion", new MobEffectInstance(ContagionEffects.IMMUNITY, MainConfig.getImmunityDuration() * 20, 0));
        LONG_CURE_POTION = registerPotion("long_cure_potion", new MobEffectInstance(ContagionEffects.IMMUNITY, MainConfig.getImmunityDuration() * 3 * 20, 0));
        // Brewing recipes are registered via data-driven JSON in data/contagion/recipe/
    }
}
