package net.petemc.contagion.infection;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.effect.ContagionInfectionEffect;
import net.petemc.contagion.sound.ContagionSounds;

/**
 * Central place for "can this attack infect?" and "infect this entity".
 * Used by all infection sources (zombie, zoglin, mod-compat mobs, infected players, airborne transmission)
 * and, for the protection value, by the client HUD.
 */
public final class InfectionHelper {
    private InfectionHelper() {}

    /**
     * Protection against infection in percent (0-100): an attack infects if a roll of 1..100 is above this value.
     * Without armor it is {@code 100 - baseInfectionChance}, each armor point adds 3 (if enabled),
     * and it never exceeds {@code 100 - minimumInfectionChance}.
     * Pure function, so the client HUD can use it with the values received from the server.
     */
    public static int protection(int baseInfectionChance, int minimumInfectionChance, boolean armorLowersInfectionChance, int armorValue) {
        int protection = baseInfectionChance > 100 ? 0 : 100 - baseInfectionChance;
        if (armorLowersInfectionChance) {
            protection += armorValue * 3;
        }
        return Math.min(protection, 100 - minimumInfectionChance);
    }

    /** Protection of the given entity with the current server config. */
    public static int protection(LivingEntity entity) {
        return protection(MainConfig.getBaseInfectionChance(), MainConfig.getMinimumInfectionChance(),
                MainConfig.isArmorLowersInfectionChance(), entity.getArmor());
    }

    /** Rolls whether an attack on the given entity infects it. */
    public static boolean rollInfection(LivingEntity target) {
        return target.getRandom().nextBetween(1, 100) > protection(target);
    }

    /**
     * Infects a player unless already infected. Players in creative or spectator mode are never infected.
     * With the Immunity effect the infection is prevented and the "infection prevented" sound plays instead.
     *
     * @return true if the player got infected
     */
    public static boolean infectPlayer(PlayerEntity target) {
        if (target.getWorld().isClient() || target.isCreative() || target.isSpectator()
                || target.hasStatusEffect(ContagionEffects.INFECTION)) {
            return false;
        }
        if (target.hasStatusEffect(ContagionEffects.IMMUNITY)) {
            target.getWorld().playSound(null, target.getX(), target.getY(), target.getZ(),
                    ContagionSounds.INFECTION_PREVENTED, SoundCategory.BLOCKS, 1.0F, 3);
            return false;
        }
        addInfection(target);
        target.sendMessage(Text.translatable("effect.contagion.infected_msg").formatted(Formatting.RED));
        return true;
    }

    /**
     * Infects a villager unless already infected. Like for players, the Immunity effect prevents the infection.
     *
     * @return true if the villager got infected
     */
    public static boolean infectVillager(VillagerEntity target) {
        if (target.getWorld().isClient() || target.hasStatusEffect(ContagionEffects.INFECTION)) {
            return false;
        }
        if (target.hasStatusEffect(ContagionEffects.IMMUNITY)) {
            target.getWorld().playSound(null, target.getX(), target.getY(), target.getZ(),
                    ContagionSounds.INFECTION_PREVENTED, SoundCategory.BLOCKS, 1.0F, 3);
            return false;
        }
        addInfection(target);
        return true;
    }

    /** Rolls and, on success, infects a player ({@link #rollInfection} + {@link #infectPlayer}). */
    public static boolean tryInfectPlayer(PlayerEntity target) {
        return rollInfection(target) && infectPlayer(target);
    }

    /** Rolls and, on success, infects a villager ({@link #rollInfection} + {@link #infectVillager}). */
    public static boolean tryInfectVillager(VillagerEntity target) {
        return rollInfection(target) && infectVillager(target);
    }

    private static void addInfection(LivingEntity target) {
        target.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, MainConfig.getInfectionDuration() * 20, 0));
        ContagionInfectionEffect.resetValues(target);
    }
}
