package net.petemc.contagion.potion;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.item.ContagionItems;
import net.petemc.contagion.mixin.BrewingRecipeRegistryMixin;
import net.petemc.contagion.mixin.StatusEffectInstanceAccessor;


public class ContagionPotions {
    public static final Potion CURE_POTION = registerPotion("cure_potion",
            new Potion(new StatusEffectInstance(ContagionEffects.IMMUNITY, MainConfig.getImmunityDuration() * 20, 0)));
    public static final Potion LONG_CURE_POTION = registerPotion("long_cure_potion",
            new Potion(new StatusEffectInstance(ContagionEffects.IMMUNITY, MainConfig.getImmunityDuration() * 3 * 20, 0)));

    /**
     * Sets the duration of the immunity effect of both cure potions (long cure: three times as long).
     * Called when the config is saved (Mod Menu), works for shorter durations too.
     */
    public static void setImmunityDuration(int seconds) {
        setDuration(CURE_POTION, seconds * 20);
        setDuration(LONG_CURE_POTION, seconds * 20 * 3);
    }

    private static void setDuration(Potion potion, int ticks) {
        ((StatusEffectInstanceAccessor) potion.getEffects().get(0)).contagion$setDuration(ticks);
    }

    private static Potion registerPotion(String name, Potion potion) {
        return Registry.register(Registries.POTION, new Identifier(Contagion.MOD_ID, name), potion);
    }

    public static void registerPotions() {
        Contagion.LOGGER.info("Registering Mod Potions for " + Contagion.MOD_ID);
        registerPotionRecipes();
    }

    private static void registerPotionRecipes() {
        BrewingRecipeRegistryMixin.invokeRegisterPotionRecipe(Potions.AWKWARD, ContagionItems.GOLD_STREAKED_FLESH,
                ContagionPotions.CURE_POTION);
        BrewingRecipeRegistryMixin.invokeRegisterPotionRecipe(ContagionPotions.CURE_POTION, Items.REDSTONE,
                ContagionPotions.LONG_CURE_POTION);
    }
}
