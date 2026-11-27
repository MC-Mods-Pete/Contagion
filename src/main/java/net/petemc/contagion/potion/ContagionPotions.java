package net.petemc.contagion.potion;

import net.fabricmc.fabric.api.registry.FabricBrewingRecipeRegistryBuilder;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.potion.Potions;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.item.ContagionItems;
import net.petemc.contagion.mixin.StatusEffectInstanceAccessor;

public class ContagionPotions {
    public static RegistryEntry<Potion> CURE_POTION;
    public static RegistryEntry<Potion> LONG_CURE_POTION;

    /**
     * Sets the duration of the immunity effect of both cure potions (long cure: three times as long).
     * Called when the config is saved (Mod Menu), works for shorter durations too.
     */
    public static void setImmunityDuration(int seconds) {
        setDuration(CURE_POTION, seconds * 20);
        setDuration(LONG_CURE_POTION, seconds * 20 * 3);
    }

    private static void setDuration(RegistryEntry<Potion> potion, int ticks) {
        ((StatusEffectInstanceAccessor) potion.value().getEffects().get(0)).contagion$setDuration(ticks);
    }

    public static RegistryEntry<Potion> registerPotion(String name, StatusEffectInstance statusEffectInstance) {
        return Registry.registerReference(Registries.POTION, Identifier.of(Contagion.MOD_ID, name), new Potion(statusEffectInstance));
    }

    public static void registerPotions() {
        CURE_POTION = registerPotion("cure_potion", new StatusEffectInstance(ContagionEffects.IMMUNITY, MainConfig.getImmunityDuration() *20, 0));
        LONG_CURE_POTION = registerPotion("long_cure_potion", new StatusEffectInstance(ContagionEffects.IMMUNITY, MainConfig.getImmunityDuration() * 3 * 20, 0));
        registerPotionRecipes();
    }

    private static void registerPotionRecipes() {
        FabricBrewingRecipeRegistryBuilder.BUILD.register(builder -> {
            builder.registerPotionRecipe(Potions.AWKWARD, ContagionItems.GOLD_STREAKED_FLESH, ContagionPotions.CURE_POTION);
            builder.registerPotionRecipe(ContagionPotions.CURE_POTION, Items.REDSTONE, ContagionPotions.LONG_CURE_POTION);
        });
    }
}
