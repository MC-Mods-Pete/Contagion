package net.petemc.contagion.effect;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.util.Identifier;
import net.petemc.contagion.Contagion;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;

public class ContagionEffects {
    public static RegistryEntry<StatusEffect> INFECTION;
    public static RegistryEntry<StatusEffect> RESET_INFECTION;
    public static RegistryEntry<StatusEffect> IMMUNITY;
    public static RegistryEntry<StatusEffect> INFECTIOUS;
    public static RegistryEntry<StatusEffect> AEROSOL_PROTECTION;

    public static void registerEffects() {
        INFECTION = registerContagionEffect("infection", new ContagionInfectionEffect(StatusEffectCategory.HARMFUL, 5592405));
        RESET_INFECTION = registerContagionEffect("reset_infection", new ContagionResetInfectionEffect(StatusEffectCategory.BENEFICIAL, 16755200));
        IMMUNITY = registerContagionEffect("immunity", new ContagionImmunityEffect(StatusEffectCategory.BENEFICIAL, 0x651b74));
        INFECTIOUS = registerContagionEffect("infectious", new ContagionInfectiousEffect(StatusEffectCategory.HARMFUL, 0xAA0000));
        AEROSOL_PROTECTION = registerContagionEffect("aerosol_protection", new ContagionAerosolProtectionEffect(StatusEffectCategory.BENEFICIAL, 0x87CEEB));
    }

    private static RegistryEntry<StatusEffect> registerContagionEffect(String name, StatusEffect statusEffect) {
        return Registry.registerReference(Registries.STATUS_EFFECT, Identifier.of(Contagion.MOD_ID, name), statusEffect);
    }
}
