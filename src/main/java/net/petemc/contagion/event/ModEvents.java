package net.petemc.contagion.event;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.Potions;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.brewing.RegisterBrewingRecipesEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingUseTotemEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.petemc.contagion.casts.InfectedEntity;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.damage_type.ContagionDamageTypes;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.effect.ContagionInfectionEffect;
import net.petemc.contagion.item.ContagionItems;
import net.petemc.contagion.network.ContagionNetworkMessages;
import net.petemc.contagion.potion.ContagionPotions;

@EventBusSubscriber (modid = Contagion.MOD_ID, bus = EventBusSubscriber.Bus.GAME)
public class ModEvents {
    @SubscribeEvent
    public static void onPlayerJoinWorld(EntityJoinLevelEvent event) {
        if(!event.getLevel().isClientSide()) {
            if(event.getEntity() instanceof ServerPlayer player) {
                ContagionNetworkMessages.sendHudInfo(player);
            }
        }
    }

    @SubscribeEvent
    public static void onRegisterBrewingRecipes(RegisterBrewingRecipesEvent event) {
        PotionBrewing.Builder builder = event.getBuilder();
        builder.addMix(Potions.AWKWARD, ContagionItems.GOLD_STREAKED_FLESH.get(), ContagionPotions.CURE_POTION);
        builder.addMix(ContagionPotions.CURE_POTION, Items.REDSTONE, ContagionPotions.LONG_CURE_POTION);
    }

    /**
     * An entity that is already infected cannot get the infection effect again (e.g. by eating Contagious Flesh):
     * vanilla would only make the shown effect longer while the infection timer keeps running.
     */
    @SubscribeEvent
    public static void onInfectionApplicable(MobEffectEvent.Applicable event) {
        if (event.getEffectInstance().is(ContagionEffects.INFECTION)
                && event.getEntity().hasEffect(ContagionEffects.INFECTION)) {
            event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /**
     * When the INFECTION effect is removed (e.g. via /effect clear, cure, immunity),
     * reset the internal infection state. This ensures that the init block in
     * ContagionInfectionEffect.applyEffectTick runs correctly on the next /effect give
     * and picks up the new duration instead of continuing with the old MainConfig value.
     */
    @SubscribeEvent
    public static void onInfectionEffectRemoved(MobEffectEvent.Remove event) {
        if (event.getEffect() instanceof ContagionInfectionEffect) {
            LivingEntity entity = event.getEntity();
            ContagionInfectionEffect.resetValues(entity);
        }
    }

    /**
     * A totem against the death by infection: with totemPreventsDyingFromInfection off it is not used,
     * otherwise the entity survives and the died-from-infection flag set before the hit is cleared again.
     * LOWEST, so no other mod cancels the totem after this (cancelled events are not received).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onTotemUsed(LivingUseTotemEvent event) {
        if (!event.getSource().is(ContagionDamageTypes.INFECTION)) return;
        if (!MainConfig.isTotemPreventsDyingFromInfection()) {
            event.setCanceled(true);
        } else if (event.getEntity() instanceof InfectedEntity infectedEntity) {
            infectedEntity.contagion_setPlayerDiedFromInfection(false);
        }
    }

    /*
    @SubscribeEvent
    public static void addContagiousFleshDropsToHordeZombies(LootTableLoadEvent event) {
        if (ModCompatibility.undeadNightsDetected()) {

            if (ModEntities.HORDE_ZOMBIE.get().getDefaultLootTable().registry() == event.getTable().getLootTableId()) {
                LootPool.Builder poolBuilder = LootPool.lootPool()
                        .setRolls(ConstantValue.exactly(1))
                        .when(LootItemRandomChanceWithEnchantedBonusCondition.randomChanceAndLootingBoost(event.getRegistries(), 0.075f, 0.025f))
                        .add(LootItem.lootTableItem(ContagionItems.CONTAGIOUS_FLESH))
                        .apply(SetItemCountFunction.setCount(UniformGenerator.between(1.0f, 2.0f)));
                event.setTable(LootTable.lootTable().withPool(poolBuilder).build());
            }




            if (ModEntities.ELITE_ZOMBIE.get().getDefaultLootTable().isPresent()) {
                if (ModEntities.ELITE_ZOMBIE.get().getDefaultLootTable().get() == event.getKey()) {
                    LootPool.Builder poolBuilder = LootPool.lootPool()
                            .setRolls(ConstantValue.exactly(1))
                            .when(LootItemRandomChanceWithEnchantedBonusCondition.randomChanceAndLootingBoost(event.getRegistries(), 0.075f, 0.025f))
                            .add(LootItem.lootTableItem(ContagionItems.CONTAGIOUS_FLESH))
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(1.0f, 2.0f)));
                    event.setTable(LootTable.lootTable().withPool(poolBuilder).build());
                }
            }

            if (ModEntities.DEMOLITION_ZOMBIE.get().getDefaultLootTable().isPresent()) {
                if (ModEntities.DEMOLITION_ZOMBIE.get().getDefaultLootTable().get() == event.getKey()) {
                    LootPool.Builder poolBuilder = LootPool.lootPool()
                            .setRolls(ConstantValue.exactly(1))
                            .when(LootItemRandomChanceWithEnchantedBonusCondition.randomChanceAndLootingBoost(event.getRegistries(), 0.075f, 0.025f))
                            .add(LootItem.lootTableItem(ContagionItems.CONTAGIOUS_FLESH))
                            .apply(SetItemCountFunction.setCount(UniformGenerator.between(1.0f, 2.0f)));
                    event.setTable(LootTable.lootTable().withPool(poolBuilder).build());
                }
            }
        }
    }

 */
}
