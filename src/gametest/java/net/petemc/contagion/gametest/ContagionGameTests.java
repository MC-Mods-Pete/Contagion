package net.petemc.contagion.gametest;

import com.mojang.authlib.GameProfile;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigHolder;
import me.shedaniel.autoconfig.annotation.ConfigEntry;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.BrewingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.casts.InfectedEntity;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.damage_type.ContagionDamageTypes;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.infection.InfectionHelper;
import net.petemc.contagion.item.ContagionItems;
import net.petemc.contagion.network.ContagionNetworkMessages;
import net.petemc.contagion.network.NetworkPayloads;
import net.petemc.contagion.potion.ContagionPotions;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.UUID;

/**
 * Headless tests for the core mechanics (run with {@code mcgradle runGameTestServer}).
 * Tests of one batch (test environment) run at the same time, config overrides are set per batch.
 */
public class ContagionGameTests {
    static final String ENV = "contagion:";
    private static final String STRUCTURE = "contagion:platform";
    /**
     * Relative height to stand on the platform. The structure is placed one block above the structure block,
     * which is the origin of relative positions, so the stone floor is at relative y = 1.
     */
    private static final double FLOOR_TOP = 2;
    private static final String CORE = "contagion_core";
    private static final String OPTIONS = "contagion_options";
    private static final String AIRBORNE = "contagion_airborne";
    private static final String AIRBORNE_VILLAGERS = "contagion_airborne_villagers";
    private static final String NO_TOTEM = "contagion_no_totem";
    private static final String HUD_SYNC = "contagion_hud_sync";
    private static final String CONFIG_SAVE = "contagion_config_save";
    /** Network channel of each test player, to look at the packets the server sends. */
    private static final Map<ServerPlayer, EmbeddedChannel> CHANNELS = new WeakHashMap<>();

    // ---------------------------------------------------------------- batch setup

    private static void commonSetup(ServerLevel level) {
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.getGameRules().set(GameRules.PVP, true, level.getServer());
        TestConfig.set("baseInfectionChance", 100);   // every hit infects
        TestConfig.set("minimumInfectionChance", 10);
        TestConfig.set("enableRandomSymptoms", false); // no random effects in the way
        TestConfig.set("totemPreventsDyingFromInfection", true);
        TestConfig.set("villagerZombieConversion", true);
        TestConfig.set("milkCuresInfection", false);
        TestConfig.set("goldenAppleCuresInfection", false);
        TestConfig.set("allowPlayersToInfectPlayers", false);
        TestConfig.set("allowPlayersToInfectVillagers", false);
        TestConfig.set("allowZombiesToInfectVillagers", false);
        TestConfig.set("enableAirborneInfection", false);
        TestConfig.set("villagerFleeFromInfectiousEntities", true);
    }

    @BatchSetup(CORE)
    public static void beforeCore(ServerLevel level) {
        commonSetup(level);
    }

    @BatchTeardown(CORE)
    public static void afterCore(ServerLevel level) {
        TestConfig.restore();
    }

    @BatchSetup(OPTIONS)
    public static void beforeOptions(ServerLevel level) {
        commonSetup(level);
        TestConfig.set("milkCuresInfection", true);
        TestConfig.set("goldenAppleCuresInfection", true);
        TestConfig.set("allowPlayersToInfectPlayers", true);
        TestConfig.set("allowPlayersToInfectVillagers", true);
        TestConfig.set("allowZombiesToInfectVillagers", true);
    }

    @BatchTeardown(OPTIONS)
    public static void afterOptions(ServerLevel level) {
        TestConfig.restore();
    }

    @BatchSetup(AIRBORNE)
    public static void beforeAirborne(ServerLevel level) {
        commonSetup(level);
        TestConfig.set("enableAirborneInfection", true);
        TestConfig.set("airborneMaxChance", 100);
        TestConfig.set("allowAirborneInfectionForVillagers", false);
    }

    @BatchTeardown(AIRBORNE)
    public static void afterAirborne(ServerLevel level) {
        TestConfig.restore();
    }

    @BatchSetup(AIRBORNE_VILLAGERS)
    public static void beforeAirborneVillagers(ServerLevel level) {
        commonSetup(level);
        TestConfig.set("enableAirborneInfection", true);
        TestConfig.set("airborneMaxChance", 100);
        TestConfig.set("allowAirborneInfectionForVillagers", true);
    }

    @BatchTeardown(AIRBORNE_VILLAGERS)
    public static void afterAirborneVillagers(ServerLevel level) {
        TestConfig.restore();
    }

    @BatchSetup(NO_TOTEM)
    public static void beforeNoTotem(ServerLevel level) {
        commonSetup(level);
        TestConfig.set("totemPreventsDyingFromInfection", false);
    }

    @BatchTeardown(NO_TOTEM)
    public static void afterNoTotem(ServerLevel level) {
        TestConfig.restore();
    }

    /** Own batch, like the other loaders (there the simulated reload reads all values from the config file again). */
    @BatchSetup(HUD_SYNC)
    public static void beforeHudSync(ServerLevel level) {
        commonSetup(level);
    }

    @BatchTeardown(HUD_SYNC)
    public static void afterHudSync(ServerLevel level) {
        TestConfig.restore();
    }

    /** Own batch: saves the config file, the durations of potions and food are global. */
    @BatchSetup(CONFIG_SAVE)
    public static void beforeConfigSave(ServerLevel level) {
        commonSetup(level);
    }

    @BatchTeardown(CONFIG_SAVE)
    public static void afterConfigSave(ServerLevel level) {
        TestConfig.restore();
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Survival server player in the test level. Like {@code GameTestHelper.makeMockServerPlayerInLevel()},
     * but in survival mode: the vanilla helper makes a creative player, and creative players are never infected.
 * The player is not ticked by the server either (that happens via the connection), so the test ticks it.
     */
    private static ServerPlayer survivalPlayer(GameTestHelper helper, double x, double z) {
        return testPlayer(helper, x, z, GameType.SURVIVAL);
    }

    private static ServerPlayer testPlayer(GameTestHelper helper, double x, double z, GameType gameType) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-player"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {}; // subclass: NeoForge config sync skips test players
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection); // fires channelActive, which sets the connection's channel
        CHANNELS.put(player, channel);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(gameType); // the GameTest level is creative, new players would be too
        clearSpawnProtection(player);
        // Server players are ticked through their network connection, which is not registered here.
        helper.onEachTick(() -> {
            if (!player.isRemoved()) player.doTick();
        });
        Vec3 pos = helper.absoluteVec(new Vec3(x, FLOOR_TOP, z));
        player.snapTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    /** A freshly joined player ignores damage until its client has loaded the level; tests need it vulnerable right away. */
    private static void clearSpawnProtection(ServerPlayer player) {
        try {
            Method markClientLoaded = ServerGamePacketListenerImpl.class.getDeclaredMethod("markClientLoaded");
            markClientLoaded.setAccessible(true);
            markClientLoaded.invoke(player.connection);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static <T extends Mob> T spawnStill(GameTestHelper helper, EntityType<T> type, double x, double z) {
        T mob = helper.spawn(type, new Vec3(x, FLOOR_TOP, z));
        mob.setNoAi(true);
        return mob;
    }

    private static InfectedEntity infected(Object entity) {
        return (InfectedEntity) entity;
    }

    private static boolean killedByInfection(ServerPlayer player) {
        DamageSource source = player.getLastDamageSource();
        return source != null && source.is(ContagionDamageTypes.INFECTION);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new GameTestAssertException(Component.literal(message), 0);
    }

    private static void finish(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer p : players) p.discard();
        helper.succeed();
    }

    /**
     * Uses up the item like a player who eats it to the end (LivingEntity.completeUsingItem): Fabric hooks
     * the golden apple cure there, ItemStack.finishUsingItem alone does not reach it.
     */
    private static void useUp(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.startUsingItem(InteractionHand.MAIN_HAND);
        try {
            Method complete = LivingEntity.class.getDeclaredMethod("completeUsingItem");
            complete.setAccessible(true);
            complete.invoke(player);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // ---------------------------------------------------------------- infection sources

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void zombieHitInfectsPlayer(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        Zombie zombie = spawnStill(helper, EntityTypes.ZOMBIE, 3.5, 2.5);
        check(zombie.doHurtTarget(helper.getLevel(), player), "zombie hit did not land");
        helper.runAfterDelay(2, () -> {
            check(player.hasEffect(ContagionEffects.INFECTION), "player not infected after zombie hit");
            check(infected(player).contagion_isPlayerInfected(), "infection state not initialised");
            finish(helper, player);
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void zoglinHitInfectsPlayer(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        Zoglin zoglin = spawnStill(helper, EntityTypes.ZOGLIN, 3.5, 2.5);
        check(zoglin.doHurtTarget(helper.getLevel(), player), "zoglin hit did not land");
        helper.runAfterDelay(2, () -> {
            check(player.hasEffect(ContagionEffects.INFECTION), "player not infected after zoglin hit");
            finish(helper, player);
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void immunityBlocksZombieInfection(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.IMMUNITY, 200));
        Zombie zombie = spawnStill(helper, EntityTypes.ZOMBIE, 3.5, 2.5);
        check(zombie.doHurtTarget(helper.getLevel(), player), "zombie hit did not land");
        helper.runAfterDelay(2, () -> {
            check(!player.hasEffect(ContagionEffects.INFECTION), "immune player got infected");
            finish(helper, player);
        });
    }

    // ---------------------------------------------------------------- course of the infection

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void infectionTimerKillsPlayer(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 40));
        helper.succeedWhen(() -> {
            check(player.isDeadOrDying(), "player still alive after the infection timer ran out");
            check(infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag not set");
            check(killedByInfection(player), "player did not die from the infection damage type");
            player.discard();
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void totemSavesPlayerFromInfection(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 40));
        helper.runAtTickTime(60, () -> {
            check(player.isAlive(), "player died although holding a totem");
            check(player.getMainHandItem().isEmpty(), "totem was not used");
            check(!player.hasEffect(ContagionEffects.INFECTION), "infection still active after the totem");
            // a later death from another cause must not count as death by infection
            check(!infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag set although the totem saved the player");
            finish(helper, player);
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void creativePlayerDoesNotDieFromInfection(GameTestHelper helper) {
        infectionEndsWithoutDeath(helper, GameType.CREATIVE);
    }

    @GameTest(environment = ENV + NO_TOTEM, structure = STRUCTURE, maxTicks = 100)
    public void creativePlayerDoesNotDieWithTotemOptionOff(GameTestHelper helper) {
        infectionEndsWithoutDeath(helper, GameType.CREATIVE);
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void spectatorDoesNotDieFromInfection(GameTestHelper helper) {
        infectionEndsWithoutDeath(helper, GameType.SPECTATOR);
    }

    private static void infectionEndsWithoutDeath(GameTestHelper helper, GameType gameType) {
        ServerPlayer player = testPlayer(helper, 2.5, 2.5, gameType);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 40));
        helper.runAtTickTime(60, () -> {
            check(player.isAlive(), gameType + " player died from the infection");
            check(player.getHealth() == player.getMaxHealth(), gameType + " player lost health: " + player.getHealth());
            check(!player.hasEffect(ContagionEffects.INFECTION), "infection did not end");
            check(!infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag set although the player survived");
            finish(helper, player);
        });
    }

    @GameTest(environment = ENV + NO_TOTEM, structure = STRUCTURE, maxTicks = 100)
    public void totemDoesNotSaveWhenDisabled(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 40));
        helper.succeedWhen(() -> {
            check(player.isDeadOrDying(), "totem saved the player although totemPreventsDyingFromInfection is off");
            // not used up: dropped with the rest of the inventory
            helper.assertItemEntityPresent(Items.TOTEM_OF_UNDYING, new BlockPos(2, 2, 2), 4);
            check(infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag not set");
            // death message "died from the Infection" instead of the generic "was killed"
            check(killedByInfection(player), "player did not die from the infection damage type");
            player.discard();
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void contagiousFleshInfects(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        eat(helper, player, ContagionItems.CONTAGIOUS_FLESH);
        helper.runAfterDelay(2, () -> {
            check(player.hasEffect(ContagionEffects.INFECTION), "eating contagious flesh did not infect");
            check(infected(player).contagion_isPlayerInfected(), "infection state not initialised");
            finish(helper, player);
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void contagiousFleshDoesNotExtendInfection(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAtTickTime(40, () -> eat(helper, player, ContagionItems.CONTAGIOUS_FLESH));
        helper.runAtTickTime(45, () -> {
            MobEffectInstance infection = player.getEffect(ContagionEffects.INFECTION);
            check(infection != null, "infection gone after eating contagious flesh");
            long timer = infected(player).contagion_getInfectionTicks();
            check(timer < 370, "infection timer was reset: " + timer);
            // the shown effect must run out together with the timer
            check(Math.abs(infection.getDuration() - timer) <= 2, "shown duration " + infection.getDuration() + " differs from the timer " + timer);
            finish(helper, player);
        });
    }

    private static void eat(GameTestHelper helper, ServerPlayer player, Item food) {
        new ItemStack(food).finishUsingItem(helper.getLevel(), player);
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void infectiousPhaseStartsAtFortyPercent(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityTypes.VILLAGER, 2.5, 2.5);
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 100));
        // infectious once at most 60 % of the timer are left, i.e. after 40 of 100 ticks
        helper.runAtTickTime(30, () -> check(!villager.hasEffect(ContagionEffects.INFECTIOUS), "infectious too early"));
        helper.runAtTickTime(50, () -> {
            check(villager.hasEffect(ContagionEffects.INFECTIOUS), "not infectious after 50 % of the timer");
            villager.discard();
            helper.succeed();
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void infectedVillagerTurnsIntoZombieVillager(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityTypes.VILLAGER, 2.5, 2.5);
        villager.setVillagerData(villager.getVillagerData().withProfession(helper.getLevel().registryAccess(), VillagerProfession.FARMER));
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 40));
        helper.succeedWhen(() -> {
            helper.assertEntityNotPresent(EntityTypes.VILLAGER);
            helper.assertEntityPresent(EntityTypes.ZOMBIE_VILLAGER);
            ZombieVillager zombie = helper.getLevel().getEntitiesOfClass(ZombieVillager.class, villager.getBoundingBox().inflate(4)).get(0);
            check(zombie.getVillagerData().profession().is(VillagerProfession.FARMER), "profession not kept");
            zombie.discard();
        });
    }

    // ---------------------------------------------------------------- HUD

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void hudOffsetMayBeNegative(GameTestHelper helper) {
        // Cloth Config: no bounds on the deltas (MainConfig.init does not check them either)
        for (String key : new String[]{"deltaX", "deltaY"}) {
            try {
                check(!MainConfig.class.getDeclaredField(key).isAnnotationPresent(ConfigEntry.BoundedDiscrete.class), key + " is bounded");
            } catch (NoSuchFieldException e) {
                throw new IllegalStateException(e);
            }
        }
        helper.succeed();
    }

    @GameTest(environment = ENV + HUD_SYNC, structure = STRUCTURE, maxTicks = 100)
    public void hudInfoIsResentAfterServerConfigReload(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        EmbeddedChannel channel = CHANNELS.get(player);
        helper.runAfterDelay(2, () -> {
            check(hudPacket(channel) != null, "no HUD values sent on join");
            // what the config save listener (Mod Menu) does on the integrated server
            ContagionNetworkMessages.sendHudInfoToAllPlayers(helper.getLevel().getServer());
        });
        helper.runAfterDelay(4, () -> {
            NetworkPayloads.hudDataPayload data = hudPacket(channel);
            check(data != null, "HUD values not sent again after the config was changed");
            check(data.baseInfectionChance() == MainConfig.getBaseInfectionChance() && data.minimumInfectionChance() == MainConfig.getMinimumInfectionChance()
                    && data.armorLowersInfectionChance() == MainConfig.isArmorLowersInfectionChance(), "wrong values sent: " + data);
            finish(helper, player);
        });
    }

    /** Takes all packets the server sent to the player so far and returns the last HUD payload. */
    private static NetworkPayloads.hudDataPayload hudPacket(EmbeddedChannel channel) {
        NetworkPayloads.hudDataPayload last = null;
        Object msg;
        while ((msg = channel.readOutbound()) != null) {
            if (msg instanceof ClientboundCustomPayloadPacket packet && packet.payload() instanceof NetworkPayloads.hudDataPayload payload) {
                last = payload;
            }
        }
        return last;
    }

    // ---------------------------------------------------------------- cures

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void curePotionCanBeBrewed(GameTestHelper helper) {
        // brewing recipes are data driven since 26.3 (recipe type minecraft:brewing)
        ItemStack awkward = PotionContents.createItemStack(Items.POTION, Potions.AWKWARD);
        ItemStack cure = brew(helper, awkward, new ItemStack(ContagionItems.GOLD_STREAKED_FLESH));
        check(potionOf(cure).is(ContagionPotions.CURE_POTION), "awkward potion + gold streaked flesh does not brew the cure potion");
        ItemStack longCure = brew(helper, cure, new ItemStack(Items.REDSTONE));
        check(potionOf(longCure).is(ContagionPotions.LONG_CURE_POTION), "cure potion + redstone does not brew the long cure potion");
        helper.succeed();
    }

    /** Since 26.3 every container needs its own brewing recipe, nothing is derived from the plain potion. */
    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void splashAndLingeringCurePotionsCanBeBrewed(GameTestHelper helper) {
        ItemStack flesh = new ItemStack(ContagionItems.GOLD_STREAKED_FLESH);
        ItemStack redstone = new ItemStack(Items.REDSTONE);
        ItemStack gunpowder = new ItemStack(Items.GUNPOWDER);
        ItemStack dragonBreath = new ItemStack(Items.DRAGON_BREATH);
        for (Item container : new Item[]{Items.SPLASH_POTION, Items.LINGERING_POTION}) {
            ItemStack cure = brew(helper, PotionContents.createItemStack(container, Potions.AWKWARD), flesh);
            checkBrewed(cure, container, ContagionPotions.CURE_POTION, "awkward " + container + " + gold streaked flesh");
            checkBrewed(brew(helper, cure, redstone), container, ContagionPotions.LONG_CURE_POTION, "cure " + container + " + redstone");
        }
        for (Holder<Potion> potion : List.of(ContagionPotions.CURE_POTION, ContagionPotions.LONG_CURE_POTION)) {
            ItemStack splash = brew(helper, PotionContents.createItemStack(Items.POTION, potion), gunpowder);
            checkBrewed(splash, Items.SPLASH_POTION, potion, potion.getRegisteredName() + " + gunpowder");
            checkBrewed(brew(helper, splash, dragonBreath), Items.LINGERING_POTION, potion, "splash " + potion.getRegisteredName() + " + dragon breath");
        }
        helper.succeed();
    }

    /** The brewing recipes must only accept their own input potion (JSON key "potions", not "potion"). */
    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void curePotionRecipesOnlyAcceptTheirInputPotion(GameTestHelper helper) {
        ItemStack water = PotionContents.createItemStack(Items.POTION, Potions.WATER);
        check(brew(helper, water, new ItemStack(ContagionItems.GOLD_STREAKED_FLESH)).isEmpty(), "water bottle + gold streaked flesh brews something");
        ItemStack swiftness = PotionContents.createItemStack(Items.POTION, Potions.SWIFTNESS);
        checkBrewed(brew(helper, swiftness, new ItemStack(Items.REDSTONE)), Items.POTION, Potions.LONG_SWIFTNESS, "swiftness potion + redstone");
        helper.succeed();
    }

    private static void checkBrewed(ItemStack result, Item container, Holder<Potion> potion, String what) {
        check(result.is(container) && potionOf(result).is(potion),
                what + " brews " + result + " " + potionOf(result).potion().map(Holder::getRegisteredName).orElse("-")
                        + " instead of " + container + " " + potion.getRegisteredName());
    }

    private static ItemStack brew(GameTestHelper helper, ItemStack potion, ItemStack reagent) {
        BrewingInput input = new BrewingInput(potion, reagent);
        return helper.getLevel().recipeAccess().getRecipeFor(RecipeType.BREWING, input, helper.getLevel())
                .map(recipe -> recipe.value().assemble(input)).orElse(ItemStack.EMPTY);
    }

    private static PotionContents potionOf(ItemStack stack) {
        return stack.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY);
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void curePotionDurationFollowsConfig(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        int configured = MainConfig.getImmunityDuration();
        try {
            // first longer, then shorter: a config reload with a smaller value must shorten the potions too
            ContagionPotions.setImmunityDuration(configured + 100);
            ContagionPotions.setImmunityDuration(30);
            check(drinkAndGetImmunity(helper, player, ContagionPotions.CURE_POTION) == 30 * 20, "cure potion does not last 30 s");
            player.removeEffect(ContagionEffects.IMMUNITY);
            check(drinkAndGetImmunity(helper, player, ContagionPotions.LONG_CURE_POTION) == 30 * 20 * 3, "long cure potion does not last 90 s");
        } finally {
            ContagionPotions.setImmunityDuration(configured);
        }
        finish(helper, player);
    }

    /** Fabric: a change in Mod Menu (config saved) applies to cure potions and contagious flesh right away. */
    @GameTest(environment = ENV + CONFIG_SAVE, structure = STRUCTURE, maxTicks = 100)
    public void configSaveUpdatesDurations(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        ConfigHolder<MainConfig> holder = AutoConfig.getConfigHolder(MainConfig.class);
        TestConfig.set("immunityDuration", 30);
        TestConfig.set("infectionDuration", 50);
        holder.save();
        try {
            check(drinkAndGetImmunity(helper, player, ContagionPotions.CURE_POTION) == 30 * 20, "cure potion does not follow the saved config");
            eat(helper, player, ContagionItems.CONTAGIOUS_FLESH);
            MobEffectInstance infection = player.getEffect(ContagionEffects.INFECTION);
            check(infection != null && infection.getDuration() == 50 * 20, "contagious flesh does not follow the saved config: " + infection);
        } finally {
            TestConfig.restore();
            holder.save();
        }
        finish(helper, player);
    }

    private static int drinkAndGetImmunity(GameTestHelper helper, ServerPlayer player, Holder<Potion> potion) {
        PotionContents.createItemStack(Items.POTION, potion).finishUsingItem(helper.getLevel(), player);
        MobEffectInstance immunity = player.getEffect(ContagionEffects.IMMUNITY);
        return immunity == null ? -1 : immunity.getDuration();
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void immunityCuresInfection(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityTypes.VILLAGER, 2.5, 2.5);
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAfterDelay(5, () -> villager.addEffect(new MobEffectInstance(ContagionEffects.IMMUNITY, 100)));
        helper.runAfterDelay(10, () -> {
            check(!villager.hasEffect(ContagionEffects.INFECTION), "immunity did not cure the infection");
            villager.discard();
            helper.succeed();
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void goldStreakedFleshResetsTimer(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 200));
        helper.runAtTickTime(60, () -> {
            check(infected(player).contagion_getInfectionTicks() < 160, "timer did not run");
            player.addEffect(new MobEffectInstance(ContagionEffects.RESET_INFECTION, 1));
        });
        helper.runAtTickTime(65, () -> {
            check(player.hasEffect(ContagionEffects.INFECTION), "infection gone instead of reset");
            check(infected(player).contagion_getInfectionTicks() > 190, "timer not reset, ticks left: " + infected(player).contagion_getInfectionTicks());
            finish(helper, player);
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void milkDoesNotCureByDefault(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAfterDelay(2, () -> {
            new ItemStack(Items.MILK_BUCKET).finishUsingItem(helper.getLevel(), player);
            check(player.hasEffect(ContagionEffects.INFECTION), "milk cured the infection although disabled");
            finish(helper, player);
        });
    }

    @GameTest(environment = ENV + OPTIONS, structure = STRUCTURE, maxTicks = 100)
    public void milkCuresWhenEnabled(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAfterDelay(2, () -> {
            new ItemStack(Items.MILK_BUCKET).finishUsingItem(helper.getLevel(), player);
            check(!player.hasEffect(ContagionEffects.INFECTION), "milk did not cure the infection");
            finish(helper, player);
        });
    }

    @GameTest(environment = ENV + OPTIONS, structure = STRUCTURE, maxTicks = 100)
    public void goldenAppleCuresWhenEnabled(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAfterDelay(2, () -> {
            useUp(player, new ItemStack(Items.GOLDEN_APPLE));
            check(!player.hasEffect(ContagionEffects.INFECTION), "golden apple did not cure the infection");
            finish(helper, player);
        });
    }

    // ---------------------------------------------------------------- spreading

    @GameTest(environment = ENV + OPTIONS, structure = STRUCTURE, maxTicks = 100)
    public void infectedPlayerInfectsPlayer(GameTestHelper helper) {
        ServerPlayer attacker = survivalPlayer(helper, 2.5, 2.5);
        ServerPlayer target = survivalPlayer(helper, 3.5, 2.5);
        attacker.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAfterDelay(2, () -> {
            attacker.attack(target);
            check(target.hasEffect(ContagionEffects.INFECTION), "attacked player not infected");
            finish(helper, attacker, target);
        });
    }

    @GameTest(environment = ENV + OPTIONS, structure = STRUCTURE, maxTicks = 100)
    public void zombieInfectsVillagerWhenEnabled(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityTypes.VILLAGER, 2.5, 2.5);
        Zombie zombie = spawnStill(helper, EntityTypes.ZOMBIE, 3.5, 2.5);
        check(zombie.doHurtTarget(helper.getLevel(), villager), "zombie hit did not land");
        helper.runAfterDelay(2, () -> {
            check(villager.hasEffect(ContagionEffects.INFECTION), "villager not infected after zombie hit");
            villager.discard();
            helper.succeed();
        });
    }

    @GameTest(environment = ENV + OPTIONS, structure = STRUCTURE, maxTicks = 100)
    public void infectedPlayerInfectsVillagerWhenEnabled(GameTestHelper helper) {
        ServerPlayer attacker = survivalPlayer(helper, 2.5, 2.5);
        Villager villager = spawnStill(helper, EntityTypes.VILLAGER, 3.5, 2.5);
        attacker.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAfterDelay(2, () -> {
            attacker.attack(villager);
            check(villager.hasEffect(ContagionEffects.INFECTION), "attacked villager not infected");
            villager.discard();
            finish(helper, attacker);
        });
    }

    @GameTest(environment = ENV + AIRBORNE, structure = STRUCTURE, maxTicks = 350)
    public void infectiousZombieInfectsNearbyPlayerThroughTheAir(GameTestHelper helper) {
        Zombie zombie = spawnStill(helper, EntityTypes.ZOMBIE, 3.5, 2.5);
        zombie.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS, 1000));
        // half a block away: 97.5 % chance per check (every 100 ticks), so 3 checks fail with p < 0.0001
        ServerPlayer player = survivalPlayer(helper, 3.0, 2.5);
        helper.succeedWhen(() -> {
            check(player.hasEffect(ContagionEffects.INFECTION), "player next to an infectious zombie not infected");
            player.discard();
            zombie.discard();
        });
    }

    /** An infectious zombie that stays put. */
    private static Zombie infectiousZombie(GameTestHelper helper, double x, double z) {
        Zombie zombie = spawnStill(helper, EntityTypes.ZOMBIE, x, z);
        zombie.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS, 1000));
        return zombie;
    }

    // ISSUE-001: allowAirborneInfectionForVillagers must also stop villagers from catching it ("transmit and receive")
    @GameTest(environment = ENV + AIRBORNE, structure = STRUCTURE, maxTicks = 400)
    public void villagerNotInfectedThroughTheAirWhenDisabled(GameTestHelper helper) {
        Zombie zombie = infectiousZombie(helper, 3.5, 2.5);
        Villager villager = spawnStill(helper, EntityTypes.VILLAGER, 3.0, 2.5);
        helper.runAtTickTime(320, () -> { // at least 3 airborne checks
            check(!villager.hasEffect(ContagionEffects.INFECTION), "villager infected through the air although disabled");
            villager.discard();
            zombie.discard();
            helper.succeed();
        });
    }

    @GameTest(environment = ENV + AIRBORNE_VILLAGERS, structure = STRUCTURE, maxTicks = 350)
    public void villagerInfectedThroughTheAirWhenEnabled(GameTestHelper helper) {
        Zombie zombie = infectiousZombie(helper, 3.5, 2.5);
        Villager villager = spawnStill(helper, EntityTypes.VILLAGER, 3.0, 2.5);
        helper.succeedWhen(() -> {
            check(villager.hasEffect(ContagionEffects.INFECTION), "villager next to an infectious zombie not infected");
            villager.discard();
            zombie.discard();
        });
    }

    // ISSUE-002: players in creative or spectator mode must not catch the infection through the air
    @GameTest(environment = ENV + AIRBORNE, structure = STRUCTURE, maxTicks = 400)
    public void creativePlayerNotInfectedThroughTheAir(GameTestHelper helper) {
        airborneIgnoresPlayer(helper, GameType.CREATIVE);
    }

    @GameTest(environment = ENV + AIRBORNE, structure = STRUCTURE, maxTicks = 400)
    public void spectatorNotInfectedThroughTheAir(GameTestHelper helper) {
        airborneIgnoresPlayer(helper, GameType.SPECTATOR);
    }

    private static void airborneIgnoresPlayer(GameTestHelper helper, GameType gameType) {
        Zombie zombie = infectiousZombie(helper, 3.5, 2.5);
        ServerPlayer player = testPlayer(helper, 3.0, 2.5, gameType);
        helper.runAtTickTime(320, () -> {
            check(!player.hasEffect(ContagionEffects.INFECTION), gameType + " player infected through the air");
            zombie.discard();
            finish(helper, player);
        });
    }

    // ISSUE-003: an infected player only spreads the infection with a hit that actually lands
    @GameTest(environment = ENV + OPTIONS, structure = STRUCTURE, maxTicks = 100)
    public void infectedPlayerDoesNotInfectWithPvpDisabled(GameTestHelper helper) {
        ServerPlayer attacker = survivalPlayer(helper, 2.5, 2.5);
        ServerPlayer target = survivalPlayer(helper, 3.5, 2.5);
        attacker.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAfterDelay(2, () -> {
            helper.getLevel().getGameRules().set(GameRules.PVP, false, helper.getLevel().getServer());
            try {
                attacker.attack(target);
            } finally {
                helper.getLevel().getGameRules().set(GameRules.PVP, true, helper.getLevel().getServer());
            }
            check(!target.hasEffect(ContagionEffects.INFECTION), "player infected although PvP is disabled");
            finish(helper, attacker, target);
        });
    }

    @GameTest(environment = ENV + OPTIONS, structure = STRUCTURE, maxTicks = 100)
    public void infectedPlayerDoesNotInfectCreativePlayer(GameTestHelper helper) {
        ServerPlayer attacker = survivalPlayer(helper, 2.5, 2.5);
        ServerPlayer target = testPlayer(helper, 3.5, 2.5, GameType.CREATIVE);
        attacker.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAfterDelay(2, () -> {
            attacker.attack(target);
            check(!target.hasEffect(ContagionEffects.INFECTION), "creative player infected by an attack");
            finish(helper, attacker, target);
        });
    }

    // ---------------------------------------------------------------- villagers

    // ISSUE-005: the conversion must keep trades, trading xp and name like the vanilla zombie conversion
    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void zombieVillagerKeepsTradesXpAndName(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityTypes.VILLAGER, 2.5, 2.5);
        villager.setVillagerData(villager.getVillagerData().withProfession(helper.getLevel().registryAccess(), VillagerProfession.FARMER));
        villager.setVillagerXp(10);
        villager.setCustomName(Component.literal("Bob"));
        check(!villager.getOffers().isEmpty(), "test villager has no trades");
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTION, 40));
        helper.succeedWhen(() -> {
            helper.assertEntityNotPresent(EntityTypes.VILLAGER);
            helper.assertEntityPresent(EntityTypes.ZOMBIE_VILLAGER);
            ZombieVillager zombie = helper.getLevel().getEntitiesOfClass(ZombieVillager.class, villager.getBoundingBox().inflate(4)).get(0);
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.getLevel().registryAccess());
            zombie.saveWithoutId(output);
            CompoundTag tag = output.buildResult();
            check(tag.getIntOr("Xp", -1) == 10, "trading xp not kept: " + tag.getIntOr("Xp", -1));
            check(tag.contains("Offers"), "trades not kept");
            check(zombie.hasCustomName() && "Bob".equals(zombie.getCustomName().getString()), "name not kept");
            check(!zombie.removeWhenFarAway(1000), "zombie villager of a traded villager would despawn");
            zombie.discard();
        });
    }

    // ISSUE-004: villagers must flee from the infectious entity itself (not from themselves)
    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void villagerSeesInfectiousVillagerAsHostile(GameTestHelper helper) {
        Villager infectious = spawnStill(helper, EntityTypes.VILLAGER, 2.5, 2.5);
        infectious.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS, 1000));
        Villager healthy = helper.spawn(EntityTypes.VILLAGER, new Vec3(4.5, FLOOR_TOP, 4.5));
        helper.succeedWhen(() -> {
            check(healthy.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null) == infectious,
                    "healthy villager does not see the infectious villager as hostile");
            healthy.discard();
            infectious.discard();
        });
    }

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 120)
    public void infectiousVillagerDoesNotFleeFromItself(GameTestHelper helper) {
        Villager villager = helper.spawn(EntityTypes.VILLAGER, new Vec3(3.5, FLOOR_TOP, 3.5));
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS, 1000));
        helper.onEachTick(() -> {
            if (!villager.isRemoved() && villager.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null) == villager) {
                throw new GameTestAssertException(Component.literal("infectious villager is its own hostile"), 0);
            }
        });
        helper.runAtTickTime(100, () -> {
            villager.discard();
            helper.succeed();
        });
    }

    // ISSUE-014: immunity must protect villagers from zombie infection too
    @GameTest(environment = ENV + OPTIONS, structure = STRUCTURE, maxTicks = 100)
    public void immunityBlocksZombieInfectionOfVillager(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityTypes.VILLAGER, 2.5, 2.5);
        villager.addEffect(new MobEffectInstance(ContagionEffects.IMMUNITY, 200));
        Zombie zombie = spawnStill(helper, EntityTypes.ZOMBIE, 3.5, 2.5);
        check(zombie.doHurtTarget(helper.getLevel(), villager), "zombie hit did not land");
        // checked right away: the immunity effect would also cure it one tick later
        check(!villager.hasEffect(ContagionEffects.INFECTION), "immune villager got infected");
        villager.discard();
        helper.succeed();
    }

    // ---------------------------------------------------------------- infection chance

    @GameTest(environment = ENV + CORE, structure = STRUCTURE, maxTicks = 100)
    public void protectionFormula(GameTestHelper helper) {
        // protection = 100 - base, + 3 per armor point if enabled, at most 100 - minimum
        check(InfectionHelper.protection(80, 10, true, 0) == 20, "no armor");
        check(InfectionHelper.protection(80, 10, true, 20) == 80, "full diamond (20 armor points)");
        check(InfectionHelper.protection(80, 10, true, 30) == 90, "capped by the minimum chance");
        check(InfectionHelper.protection(80, 10, false, 20) == 20, "armor ignored when disabled");
        check(InfectionHelper.protection(100, 10, true, 0) == 0, "base 100 % means no protection");
        helper.succeed();
    }
}
