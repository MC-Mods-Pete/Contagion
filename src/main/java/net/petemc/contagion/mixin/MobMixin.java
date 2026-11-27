package net.petemc.contagion.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.petemc.contagion.infection.InfectionHelper;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.util.ModCompatibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Zombie-like mobs of other mods (Mutants and Zombies), detected by their entity id.
 * Mobs that extend ZombieEntity are left to ZombieEntityMixin: ZombieEntity.tryAttack calls MobEntity.tryAttack,
 * so they would roll for the infection (and for spawning as a spreader) twice.
 */
@Mixin(MobEntity.class)
public class MobMixin {

    private static boolean isCompatNonZombie(Entity entity) {
        return !(entity instanceof ZombieEntity) && ModCompatibility.isCompatZombie(entity);
    }

    @Inject(method = "initialize", at = @At("TAIL"))
    public void finalizeSpawn(CallbackInfoReturnable<LivingEntity> cir) {
        MobEntity mob = (MobEntity) (Object) this;
        if (!isCompatNonZombie(mob)) return;
        if (MainConfig.isAllowZombiesToSpawnInfectious()) {
            if (mob.getRandom().nextBetween(1, 1000) <= MainConfig.getChanceForZombieToSpawnInfectious()) {
                mob.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTIOUS, 600 * 20 ,0));
            }
        }
    }

    /** Runs only after a successful hit (vanilla calls onAttacking only then). */
    @Inject(method = "tryAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/mob/MobEntity;onAttacking(Lnet/minecraft/entity/Entity;)V", shift = At.Shift.BEFORE))
    public void doHurtTarget(Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (!isCompatNonZombie((Entity) (Object) this)) return;
        if (target instanceof PlayerEntity player) {
            InfectionHelper.tryInfectPlayer(player);
        } else if (target instanceof VillagerEntity villager && MainConfig.isAllowZombiesToInfectVillagers()) {
            InfectionHelper.tryInfectVillager(villager);
        }
    }
}
