package net.petemc.contagion.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.infection.InfectionHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(Zombie.class)
public class ZombieEntityMixin {
    @Inject(method = "finalizeSpawn", at = @At("TAIL"))
    public void finalizeSpawn(CallbackInfoReturnable<LivingEntity> cir) {
        if (MainConfig.isAllowZombiesToSpawnInfectious()) {
            Zombie zombie = (Zombie) (Object) this;
            if (zombie.getRandom().nextIntBetweenInclusive(1, 1000) <= MainConfig.getChanceForZombieToSpawnInfectious()) {
                zombie.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS, 600 * 20 ,0));
            }
        }
    }

    /** Runs only after a successful hit (vanilla checks the hurt result before getCurrentDifficultyAt). */
    @Inject(method = "doHurtTarget", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;getCurrentDifficultyAt(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/DifficultyInstance;", shift = At.Shift.BEFORE))
    public void doHurtTarget(ServerLevel level, Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (target instanceof Player player) {
            InfectionHelper.tryInfectPlayer(player);
        } else if (target instanceof Villager villager && MainConfig.isAllowZombiesToInfectVillagers()) {
            InfectionHelper.tryInfectVillager(villager);
        }
    }
}
