package net.petemc.contagion.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.infection.InfectionHelper;
import net.petemc.contagion.util.ModCompatibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zombie-like mobs of other mods (Mutants and Zombies), detected by their entity id.
 * Mobs that extend Zombie are left to ZombieEntityMixin: Zombie.doHurtTarget calls Mob.doHurtTarget,
 * so they would roll for the infection (and for spawning as a spreader) twice.
 */
@Mixin(Mob.class)
public class MobMixin {

    private static boolean isCompatNonZombie(Entity entity) {
        return !(entity instanceof Zombie) && ModCompatibility.isCompatZombie(entity);
    }

    @Inject(method = "finalizeSpawn", at = @At("TAIL"))
    public void finalizeSpawn(CallbackInfoReturnable<LivingEntity> cir) {
        Mob mob = (Mob) (Object) this;
        if (!isCompatNonZombie(mob)) return;
        if (MainConfig.isAllowZombiesToSpawnInfectious()) {
            if (mob.getRandom().nextIntBetweenInclusive(1, 1000) <= MainConfig.getChanceForZombieToSpawnInfectious()) {
                mob.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS, 600 * 20 ,0));
            }
        }
    }

    /** Runs only after a successful hit (vanilla calls setLastHurtMob only then). */
    @Inject(method = "doHurtTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Mob;setLastHurtMob(Lnet/minecraft/world/entity/Entity;)V", shift = At.Shift.BEFORE))
    public void doHurtTarget(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (!isCompatNonZombie((Entity) (Object) this)) return;
        if (target instanceof Player player) {
            InfectionHelper.tryInfectPlayer(player);
        } else if (target instanceof Villager villager && MainConfig.isAllowZombiesToInfectVillagers()) {
            InfectionHelper.tryInfectVillager(villager);
        }
    }
}
