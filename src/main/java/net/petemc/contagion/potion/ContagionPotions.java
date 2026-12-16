package net.petemc.contagion.potion;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.mixin.MobEffectInstanceAccessor;
import net.petemc.contagion.mixin.MobEffectInstanceAccessor;

public class ContagionPotions {
    public static final DeferredRegister<Potion> POTIONS =
            DeferredRegister.create(BuiltInRegistries.POTION, Contagion.MOD_ID);

    public static final Holder<Potion> CURE_POTION = POTIONS.register("cure_potion",
            () -> new Potion("cure_potion", new MobEffectInstance(ContagionEffects.IMMUNITY, MainConfig.getImmunityDuration() * 20, 0)));
    public static final Holder<Potion> LONG_CURE_POTION = POTIONS.register("long_cure_potion",
            () -> new Potion("long_cure_potion", new MobEffectInstance(ContagionEffects.IMMUNITY, MainConfig.getImmunityDuration() * 20 * 3, 0)));

    /**
     * Sets the duration of the immunity effect of both cure potions (long cure: three times as long).
     * Called when the server config is loaded or reloaded, works for shorter durations too.
     */
    public static void setImmunityDuration(int seconds) {
        setDuration(CURE_POTION.value(), seconds * 20);
        setDuration(LONG_CURE_POTION.value(), seconds * 20 * 3);
    }

    private static void setDuration(Potion potion, int ticks) {
        ((MobEffectInstanceAccessor) potion.getEffects().getFirst()).contagion$setDuration(ticks);
    }

    public static void register(IEventBus eventBus) {
        POTIONS.register(eventBus);
    }
}
