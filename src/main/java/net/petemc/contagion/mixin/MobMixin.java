package net.petemc.contagion.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.effect.ContagionInfectionEffect;
import net.petemc.contagion.sound.ContagionSounds;
import net.petemc.contagion.util.ModCompatibility;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;


@Mixin(MobEntity.class)
public class MobMixin {

    @Inject(method = "initialize", at = @At("TAIL"))
    public void finalizeSpawn(CallbackInfoReturnable<LivingEntity> cir) {
        MobEntity mob = (MobEntity) (Object) this;
        boolean flag = ModCompatibility.isMobHasMutantsAndZombiesZombieId(mob);
        if (!flag) return;
        if (MainConfig.isAllowZombiesToSpawnInfectious()) {
            if (mob.getRandom().nextBetween(1, 1000) <= MainConfig.getChanceForZombieToSpawnInfectious()) {
                mob.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTIOUS, 600 * 20 ,0));
            }
        }
    }

    @Inject(method = "tryAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/mob/MobEntity;onAttacking(Lnet/minecraft/entity/Entity;)V", shift = At.Shift.BEFORE))
    public void doHurtTarget(Entity target, CallbackInfoReturnable<Boolean> cir) {
        Entity entity = (Entity) (Object) this;
        boolean flag = ModCompatibility.isMobHasMutantsAndZombiesZombieId(entity);
        if (!flag) return;
        if (target instanceof PlayerEntity pPlayer) {
            int randomValue = pPlayer.getRandom().nextBetween(1, 100);
            int effectiveInfectChance = getEffectiveInfectChance(pPlayer);
            if (randomValue > effectiveInfectChance) {
                if (!pPlayer.hasStatusEffect(ContagionEffects.INFECTION)) {
                    if (pPlayer.hasStatusEffect(ContagionEffects.IMMUNITY)) {
                        pPlayer.getWorld().playSound(null, pPlayer.getX(), pPlayer.getY(), pPlayer.getZ(), ContagionSounds.INFECTION_PREVENTED, SoundCategory.BLOCKS, 1.0F, 3);
                    } else {
                        if (!pPlayer.getWorld().isClient()) {
                            pPlayer.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, MainConfig.getInfectionDuration() * 20, 0));
                            ContagionInfectionEffect.resetValues(pPlayer);
                            pPlayer.sendMessage(Text.translatable("effect.contagion.infected_msg").formatted(Formatting.RED));
                        }
                    }
                }
            }
        } else if (target instanceof VillagerEntity villagerTarget) {
            if (!MainConfig.isAllowZombiesToInfectVillagers()) return;
            int randomValue = villagerTarget.getRandom().nextBetween(1, 100);
            int effectiveInfectChance = getEffectiveInfectChance(villagerTarget);
            if (randomValue > effectiveInfectChance) {
                if (!villagerTarget.hasStatusEffect(ContagionEffects.INFECTION)) {
                    if (!villagerTarget.getWorld().isClient()) {
                        villagerTarget.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, MainConfig.getInfectionDuration() * 20, 0));
                        ContagionInfectionEffect.resetValues(villagerTarget);
                    }
                }
            }
        }
    }

    @Unique
    private static int getEffectiveInfectChance(LivingEntity _entity) {
        int effectInfect;
        if (MainConfig.getBaseInfectionChance() > 100) {
            effectInfect = 0;
        } else {
            effectInfect = 100 - MainConfig.getBaseInfectionChance();
        }
        if (MainConfig.isArmorLowersInfectionChance()) {
            effectInfect = effectInfect + (_entity.getArmor() * 3);
        }
        if (effectInfect > (100 - MainConfig.getMinimumInfectionChance())) {
            effectInfect = 100 - MainConfig.getMinimumInfectionChance();
        }
        return effectInfect;
    }
}
