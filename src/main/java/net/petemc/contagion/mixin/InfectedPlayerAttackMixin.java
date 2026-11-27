package net.petemc.contagion.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.petemc.contagion.infection.InfectionHelper;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * When an infected player attacks another player or a Villager, there is a chance to spread
 * the infection (same chance as a zombie hit). Only hits that land count: no infection with PvP
 * disabled, against creative players or when another mod cancels the attack.
 * Can be disabled via the config options "allowPlayersToInfectPlayers" and "allowPlayersToInfectVillagers".
 */
@Mixin(PlayerEntity.class)
public class InfectedPlayerAttackMixin {

    /** Runs only after a hit that landed (vanilla calls onAttacking only when damage() returned true). */
    @Inject(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/PlayerEntity;onAttacking(Lnet/minecraft/entity/Entity;)V", shift = At.Shift.BEFORE))
    public void attack(Entity target, CallbackInfo ci) {
        PlayerEntity attacker = (PlayerEntity) (Object) this;

        // Only spread infection if the attacking player is currently infected
        if (!attacker.hasStatusEffect(ContagionEffects.INFECTION)) return;

        if (target instanceof PlayerEntity targetPlayer) {
            if (MainConfig.isAllowPlayersToInfectPlayers()) {
                InfectionHelper.tryInfectPlayer(targetPlayer);
            }
        } else if (target instanceof VillagerEntity villager) {
            if (MainConfig.isAllowPlayersToInfectVillagers() && InfectionHelper.tryInfectVillager(villager)) {
                villager.getWorld().playSound(null, villager.getX(), villager.getY(), villager.getZ(),
                        SoundEvents.ENTITY_VILLAGER_HURT, SoundCategory.BLOCKS, 1.0F, 3f);
            }
        }
    }
}
