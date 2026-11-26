package net.petemc.contagion.util;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.config.MainConfig;

public class ModCompatibility {
    public static void init() {
        if (undeadNightsDetected()) {
            Contagion.LOGGER.info("Undead Nights mod detected. Horde Zombies will drop Contagious Flesh.");
        }
    }

    public static boolean undeadNightsDetected() {
        return FabricLoader.getInstance().isModLoaded("undeadnights");
    }

    /** True for zombie-like mobs of supported mods (if enabled in the config), they infect like zombies. */
    public static boolean isCompatZombie(Entity entity) {
        return isMobHasMutantsAndZombiesZombieId(entity);
    }

    /**
     * Check if the entity is one of the zombies of Mutants and Zombies (namespace "mutantszombies").
     */
    public static boolean isMobHasMutantsAndZombiesZombieId(Entity entity) {
        if (!MainConfig.isMutantsZombiesModCompat()) return false;
        Identifier mobId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (mobId == null) return false;
        String id = mobId.toString().toLowerCase();
        boolean flag = id.contains("mutantszombies");
        boolean flag2 = id.contains("blister") || id.contains("split") || id.contains("zombie_brute") || id.contains("mutant_zombie");
        return flag && flag2;
    }
}
