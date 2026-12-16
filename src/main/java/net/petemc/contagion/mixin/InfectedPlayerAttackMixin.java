package net.petemc.contagion.mixin;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.infection.InfectionHelper;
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
@Mixin(Player.class)
public class InfectedPlayerAttackMixin {

    /** Runs only after a hit that landed (vanilla calls setLastHurtMob only when hurt() returned true). */
    @Inject(method = "attack", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;setLastHurtMob(Lnet/minecraft/world/entity/Entity;)V", shift = At.Shift.BEFORE))
    public void attack(Entity target, CallbackInfo ci) {
        Player attacker = (Player) (Object) this;
        // Only spread infection if the attacking player is currently infected
        if (!attacker.hasEffect(ContagionEffects.INFECTION)) return;

        if (target instanceof Player targetPlayer) {
            if (MainConfig.isAllowPlayersToInfectPlayers()) {
                InfectionHelper.tryInfectPlayer(targetPlayer);
            }
        } else if (target instanceof Villager villager) {
            if (MainConfig.isAllowPlayersToInfectVillagers() && InfectionHelper.tryInfectVillager(villager)) {
                villager.level().playSound(null, villager.getX(), villager.getY(), villager.getZ(),
                        SoundEvents.VILLAGER_HURT, SoundSource.BLOCKS, 1.0F, 3f);
            }
        }
    }
}
