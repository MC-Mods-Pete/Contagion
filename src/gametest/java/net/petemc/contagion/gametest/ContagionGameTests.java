package net.petemc.contagion.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.test.AfterBatch;
import net.minecraft.test.BeforeBatch;
import net.minecraft.test.GameTest;
import net.minecraft.test.GameTestException;
import net.minecraft.test.TestContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.ClientConnection;
import net.minecraft.text.Text;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import net.minecraft.server.network.ConnectedClientData;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.world.Difficulty;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.util.Hand;
import net.minecraft.entity.effect.StatusEffectInstance;
import me.shedaniel.autoconfig.annotation.ConfigEntry;
import me.shedaniel.autoconfig.AutoConfig;
import me.shedaniel.autoconfig.ConfigHolder;
import net.minecraft.entity.EntityType;
import net.minecraft.network.packet.s2c.common.CustomPayloadS2CPacket;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.mob.ZoglinEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.mob.ZombieVillagerEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.village.VillagerProfession;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.potion.Potion;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.potion.Potions;
import net.minecraft.world.GameMode;
import net.minecraft.util.math.Vec3d;
import net.minecraft.recipe.BrewingRecipeRegistry;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.casts.InfectedEntity;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.damage_type.ContagionDamageTypes;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.network.ContagionNetworkMessages;
import net.petemc.contagion.network.NetworkPayloads;
import net.petemc.contagion.infection.InfectionHelper;
import net.petemc.contagion.item.ContagionItems;
import net.petemc.contagion.potion.ContagionPotions;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Headless tests for the core mechanics (run with {@code mcgradle runGameTestServer}).
 * Tests of one batch run at the same time, config overrides are set per batch.
 */
public class ContagionGameTests {
    private static final String TEMPLATE = "contagion:platform";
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
    private static final String CONFIG_SAVE = "contagion_config_save";
    private static final String HUD_SYNC = "contagion_hud_sync";
    /** Network channel of each test player, to look at the packets the server sends. */
    private static final Map<ServerPlayerEntity, EmbeddedChannel> CHANNELS = new WeakHashMap<>();

    // ---------------------------------------------------------------- batch setup

    private static void commonSetup(ServerWorld level) {
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.getServer().setPvpEnabled(true);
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

    @BeforeBatch(batchId = CORE)
    public static void beforeCore(ServerWorld level) {
        commonSetup(level);
    }

    @AfterBatch(batchId = CORE)
    public static void afterCore(ServerWorld level) {
        TestConfig.restore();
    }

    @BeforeBatch(batchId = OPTIONS)
    public static void beforeOptions(ServerWorld level) {
        commonSetup(level);
        TestConfig.set("milkCuresInfection", true);
        TestConfig.set("goldenAppleCuresInfection", true);
        TestConfig.set("allowPlayersToInfectPlayers", true);
        TestConfig.set("allowPlayersToInfectVillagers", true);
        TestConfig.set("allowZombiesToInfectVillagers", true);
    }

    @AfterBatch(batchId = OPTIONS)
    public static void afterOptions(ServerWorld level) {
        TestConfig.restore();
    }

    @BeforeBatch(batchId = AIRBORNE)
    public static void beforeAirborne(ServerWorld level) {
        commonSetup(level);
        TestConfig.set("enableAirborneInfection", true);
        TestConfig.set("airborneMaxChance", 100);
        TestConfig.set("allowAirborneInfectionForVillagers", false);
    }

    @AfterBatch(batchId = AIRBORNE)
    public static void afterAirborne(ServerWorld level) {
        TestConfig.restore();
    }

    @BeforeBatch(batchId = AIRBORNE_VILLAGERS)
    public static void beforeAirborneVillagers(ServerWorld level) {
        commonSetup(level);
        TestConfig.set("enableAirborneInfection", true);
        TestConfig.set("airborneMaxChance", 100);
        TestConfig.set("allowAirborneInfectionForVillagers", true);
    }

    @AfterBatch(batchId = AIRBORNE_VILLAGERS)
    public static void afterAirborneVillagers(ServerWorld level) {
        TestConfig.restore();
    }

    @BeforeBatch(batchId = NO_TOTEM)
    public static void beforeNoTotem(ServerWorld level) {
        commonSetup(level);
        TestConfig.set("totemPreventsDyingFromInfection", false);
    }

    @AfterBatch(batchId = NO_TOTEM)
    public static void afterNoTotem(ServerWorld level) {
        TestConfig.restore();
    }

    /** Own batch: saves the config file, the durations of potions and food are global. */
    @BeforeBatch(batchId = CONFIG_SAVE)
    public static void beforeConfigSave(ServerWorld level) {
        commonSetup(level);
    }

    @AfterBatch(batchId = CONFIG_SAVE)
    public static void afterConfigSave(ServerWorld level) {
        TestConfig.restore();
    }

    /** Own batch, like the other loaders (there the simulated reload reads all values from the config file again). */
    @BeforeBatch(batchId = HUD_SYNC)
    public static void beforeHudSync(ServerWorld level) {
        commonSetup(level);
    }

    @AfterBatch(batchId = HUD_SYNC)
    public static void afterHudSync(ServerWorld level) {
        TestConfig.restore();
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Survival server player in the test level. Like {@code TestContext.createMockCreativeServerPlayerInWorld()}
     * (connection with an embedded Netty channel, so packets sent to the player do not crash the test),
     * but in survival mode. The player is not ticked by the server (that happens via the connection), so the test ticks it.
     */
    private static ServerPlayerEntity survivalPlayer(TestContext helper, double x, double z) {
        return testPlayer(helper, x, z, GameMode.SURVIVAL);
    }

    private static ServerPlayerEntity testPlayer(TestContext helper, double x, double z, GameMode gameType) {
        ServerWorld level = helper.getWorld();
        GameProfile profile = new GameProfile(UUID.randomUUID(), "test-player");
        ServerPlayerEntity player = new ServerPlayerEntity(level.getServer(), level, profile, SyncedClientOptions.createDefault());
        ClientConnection connection = new ClientConnection(NetworkSide.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection); // fires channelActive, which sets the connection's channel
        CHANNELS.put(player, channel);
        level.getServer().getPlayerManager().onPlayerConnect(connection, player, ConnectedClientData.createDefault(profile, false));
        player.changeGameMode(gameType);
        clearSpawnProtection(player);
        // Server players are ticked through their network connection, which is not registered here.
        helper.runAtEveryTick(() -> {
            if (!player.isRemoved()) player.playerTick();
        });
        Vec3d pos = helper.getAbsolute(new Vec3d(x, FLOOR_TOP, z));
        player.refreshPositionAndAngles(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    /** A freshly joined player ignores damage for 60 ticks; tests need it vulnerable right away. */
    private static void clearSpawnProtection(ServerPlayerEntity player) {
        try {
            Field f = ServerPlayerEntity.class.getDeclaredField("joinInvulnerabilityTicks");
            f.setAccessible(true);
            f.setInt(player, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static <T extends MobEntity> T spawnStill(TestContext helper, EntityType<T> type, double x, double z) {
        T mob = helper.spawnEntity(type, new Vec3d(x, FLOOR_TOP, z));
        mob.setAiDisabled(true);
        return mob;
    }

    private static InfectedEntity infected(Object entity) {
        return (InfectedEntity) entity;
    }

    private static boolean killedByInfection(ServerPlayerEntity player) {
        DamageSource source = player.getRecentDamageSource();
        return source != null && source.isOf(ContagionDamageTypes.INFECTION);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new GameTestException(message);
    }

    private static void finish(TestContext helper, ServerPlayerEntity... players) {
        for (ServerPlayerEntity p : players) p.discard();
        helper.complete();
    }

    // ---------------------------------------------------------------- infection sources

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void zombieHitInfectsPlayer(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        ZombieEntity zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        check(zombie.tryAttack(player), "zombie hit did not land");
        helper.waitAndRun(2, () -> {
            check(player.hasStatusEffect(ContagionEffects.INFECTION), "player not infected after zombie hit");
            check(infected(player).contagion_isPlayerInfected(), "infection state not initialised");
            finish(helper, player);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void zoglinHitInfectsPlayer(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        ZoglinEntity zoglin = spawnStill(helper, EntityType.ZOGLIN, 3.5, 2.5);
        check(zoglin.tryAttack(player), "zoglin hit did not land");
        helper.waitAndRun(2, () -> {
            check(player.hasStatusEffect(ContagionEffects.INFECTION), "player not infected after zoglin hit");
            finish(helper, player);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void immunityBlocksZombieInfection(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.IMMUNITY, 200));
        ZombieEntity zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        check(zombie.tryAttack(player), "zombie hit did not land");
        helper.waitAndRun(2, () -> {
            check(!player.hasStatusEffect(ContagionEffects.INFECTION), "immune player got infected");
            finish(helper, player);
        });
    }

    // ---------------------------------------------------------------- HUD

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void hudOffsetMayBeNegative(TestContext helper) {
        // Cloth Config: no bounds on the deltas (MainConfig.init does not check them either)
        for (String key : new String[]{"deltaX", "deltaY"}) {
            try {
                check(!MainConfig.class.getDeclaredField(key).isAnnotationPresent(ConfigEntry.BoundedDiscrete.class), key + " is bounded");
            } catch (NoSuchFieldException e) {
                throw new IllegalStateException(e);
            }
        }
        helper.complete();
    }

    @GameTest(templateName = TEMPLATE, batchId = HUD_SYNC)
    public static void hudInfoIsResentAfterServerConfigReload(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        EmbeddedChannel channel = CHANNELS.get(player);
        helper.waitAndRun(2, () -> {
            check(hudPacket(channel) != null, "no HUD values sent on join");
            // what the config save listener (Mod Menu) does on the integrated server
            ContagionNetworkMessages.sendHudInfoToAllPlayers(helper.getWorld().getServer());
        });
        helper.waitAndRun(4, () -> {
            NetworkPayloads.hudDataPayload data = hudPacket(channel);
            check(data != null, "HUD values not sent again after the config was changed");
            int base = data.baseInfectionChance();
            int min = data.minimumInfectionChance();
            boolean armor = data.armorLowersInfectionChance();
            check(base == MainConfig.getBaseInfectionChance() && min == MainConfig.getMinimumInfectionChance()
                    && armor == MainConfig.isArmorLowersInfectionChance(), "wrong values sent: " + base + ", " + min + ", " + armor);
            finish(helper, player);
        });
    }

    /** Takes all packets the server sent to the player so far and returns the last HUD payload. */
    private static NetworkPayloads.hudDataPayload hudPacket(EmbeddedChannel channel) {
        NetworkPayloads.hudDataPayload last = null;
        Object msg;
        while ((msg = channel.readOutbound()) != null) {
            if (msg instanceof CustomPayloadS2CPacket packet && packet.payload() instanceof NetworkPayloads.hudDataPayload payload) {
                last = payload;
            }
        }
        return last;
    }

    // ---------------------------------------------------------------- course of the infection

    @GameTest(templateName = TEMPLATE, batchId = CORE, tickLimit = 100)
    public static void infectionTimerKillsPlayer(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 40));
        helper.addInstantFinalTask(() -> {
            check(player.isDead(), "player still alive after the infection timer ran out");
            check(infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag not set");
            check(killedByInfection(player), "player did not die from the infection damage type");
            player.discard();
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE, tickLimit = 100)
    public static void totemSavesPlayerFromInfection(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 40));
        helper.runAtTick(60, () -> {
            check(player.isAlive(), "player died although holding a totem");
            check(player.getMainHandStack().isEmpty(), "totem was not used");
            check(!player.hasStatusEffect(ContagionEffects.INFECTION), "infection still active after the totem");
            // a later death from another cause must not count as death by infection
            check(!infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag set although the totem saved the player");
            finish(helper, player);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE, tickLimit = 100)
    public static void creativePlayerDoesNotDieFromInfection(TestContext helper) {
        infectionEndsWithoutDeath(helper, GameMode.CREATIVE);
    }

    @GameTest(templateName = TEMPLATE, batchId = NO_TOTEM, tickLimit = 100)
    public static void creativePlayerDoesNotDieWithTotemOptionOff(TestContext helper) {
        infectionEndsWithoutDeath(helper, GameMode.CREATIVE);
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE, tickLimit = 100)
    public static void spectatorDoesNotDieFromInfection(TestContext helper) {
        infectionEndsWithoutDeath(helper, GameMode.SPECTATOR);
    }

    private static void infectionEndsWithoutDeath(TestContext helper, GameMode gameType) {
        ServerPlayerEntity player = testPlayer(helper, 2.5, 2.5, gameType);
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 40));
        helper.runAtTick(60, () -> {
            check(player.isAlive(), gameType + " player died from the infection");
            check(player.getHealth() == player.getMaxHealth(), gameType + " player lost health: " + player.getHealth());
            check(!player.hasStatusEffect(ContagionEffects.INFECTION), "infection did not end");
            check(!infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag set although the player survived");
            finish(helper, player);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = NO_TOTEM, tickLimit = 100)
    public static void totemDoesNotSaveWhenDisabled(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 40));
        helper.addInstantFinalTask(() -> {
            check(player.isDead(), "totem saved the player although totemPreventsDyingFromInfection is off");
            // not used up: dropped with the rest of the inventory
            helper.expectItemAt(Items.TOTEM_OF_UNDYING, new BlockPos(2, 2, 2), 4);
            check(infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag not set");
            // death message "died from the Infection" instead of the generic "was killed"
            check(killedByInfection(player), "player did not die from the infection damage type");
            player.discard();
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void contagiousFleshInfects(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        eat(helper, player, ContagionItems.CONTAGIOUS_FLESH);
        helper.waitAndRun(2, () -> {
            check(player.hasStatusEffect(ContagionEffects.INFECTION), "eating contagious flesh did not infect");
            check(infected(player).contagion_isPlayerInfected(), "infection state not initialised");
            finish(helper, player);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void contagiousFleshDoesNotExtendInfection(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 400));
        helper.runAtTick(40, () -> eat(helper, player, ContagionItems.CONTAGIOUS_FLESH));
        helper.runAtTick(45, () -> {
            StatusEffectInstance infection = player.getStatusEffect(ContagionEffects.INFECTION);
            check(infection != null, "infection gone after eating contagious flesh");
            long timer = infected(player).contagion_getInfectionTicks();
            check(timer < 370, "infection timer was reset: " + timer);
            // the shown effect must run out together with the timer
            check(Math.abs(infection.getDuration() - timer) <= 2, "shown duration " + infection.getDuration() + " differs from the timer " + timer);
            finish(helper, player);
        });
    }

    private static void eat(TestContext helper, ServerPlayerEntity player, Item food) {
        new ItemStack(food).finishUsing(helper.getWorld(), player);
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void infectiousPhaseStartsAtFortyPercent(TestContext helper) {
        VillagerEntity villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 100));
        // infectious once at most 60 % of the timer are left, i.e. after 40 of 100 ticks
        helper.runAtTick(30, () -> check(!villager.hasStatusEffect(ContagionEffects.INFECTIOUS), "infectious too early"));
        helper.runAtTick(50, () -> {
            check(villager.hasStatusEffect(ContagionEffects.INFECTIOUS), "not infectious after 50 % of the timer");
            villager.discard();
            helper.complete();
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE, tickLimit = 100)
    public static void infectedVillagerTurnsIntoZombieVillager(TestContext helper) {
        VillagerEntity villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.setVillagerData(villager.getVillagerData().withProfession(VillagerProfession.FARMER));
        villager.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 40));
        helper.addInstantFinalTask(() -> {
            helper.dontExpectEntity(EntityType.VILLAGER);
            helper.expectEntity(EntityType.ZOMBIE_VILLAGER);
            ZombieVillagerEntity zombie = helper.getWorld().getEntitiesByClass(ZombieVillagerEntity.class, villager.getBoundingBox().expand(4), e -> true).get(0);
            check(zombie.getVillagerData().getProfession() == VillagerProfession.FARMER, "profession not kept");
            zombie.discard();
        });
    }

    // ---------------------------------------------------------------- cures

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void curePotionCanBeBrewed(TestContext helper) {
        BrewingRecipeRegistry brewing = helper.getWorld().getBrewingRecipeRegistry();
        ItemStack awkward = PotionContentsComponent.createStack(Items.POTION, Potions.AWKWARD);
        ItemStack cure = brewing.craft(new ItemStack(ContagionItems.GOLD_STREAKED_FLESH), awkward);
        check(isPotion(cure, ContagionPotions.CURE_POTION), "awkward potion + gold streaked flesh does not brew the cure potion");
        ItemStack longCure = brewing.craft(new ItemStack(Items.REDSTONE), cure);
        check(isPotion(longCure, ContagionPotions.LONG_CURE_POTION), "cure potion + redstone does not brew the long cure potion");
        helper.complete();
    }

    private static boolean isPotion(ItemStack stack, RegistryEntry<Potion> potion) {
        PotionContentsComponent contents = stack.get(DataComponentTypes.POTION_CONTENTS);
        return contents != null && contents.matches(potion);
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void curePotionDurationFollowsConfig(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        int configured = MainConfig.getImmunityDuration();
        try {
            // first longer, then shorter: a config reload with a smaller value must shorten the potions too
            ContagionPotions.setImmunityDuration(configured + 100);
            ContagionPotions.setImmunityDuration(30);
            check(drinkAndGetImmunity(helper, player, ContagionPotions.CURE_POTION) == 30 * 20, "cure potion does not last 30 s");
            player.removeStatusEffect(ContagionEffects.IMMUNITY);
            check(drinkAndGetImmunity(helper, player, ContagionPotions.LONG_CURE_POTION) == 30 * 20 * 3, "long cure potion does not last 90 s");
        } finally {
            ContagionPotions.setImmunityDuration(configured);
        }
        finish(helper, player);
    }

    /** Fabric: a change in Mod Menu (config saved) applies to cure potions and contagious flesh right away. */
    @GameTest(templateName = TEMPLATE, batchId = CONFIG_SAVE)
    public static void configSaveUpdatesDurations(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        ConfigHolder<MainConfig> holder = AutoConfig.getConfigHolder(MainConfig.class);
        TestConfig.set("immunityDuration", 30);
        TestConfig.set("infectionDuration", 50);
        holder.save();
        try {
            check(drinkAndGetImmunity(helper, player, ContagionPotions.CURE_POTION) == 30 * 20, "cure potion does not follow the saved config");
            eat(helper, player, ContagionItems.CONTAGIOUS_FLESH);
            StatusEffectInstance infection = player.getStatusEffect(ContagionEffects.INFECTION);
            check(infection != null && infection.getDuration() == 50 * 20, "contagious flesh does not follow the saved config: " + infection);
        } finally {
            TestConfig.restore();
            holder.save();
        }
        finish(helper, player);
    }

    private static int drinkAndGetImmunity(TestContext helper, ServerPlayerEntity player, RegistryEntry<Potion> potion) {
        PotionContentsComponent.createStack(Items.POTION, potion).finishUsing(helper.getWorld(), player);
        StatusEffectInstance immunity = player.getStatusEffect(ContagionEffects.IMMUNITY);
        return immunity == null ? -1 : immunity.getDuration();
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void immunityCuresInfection(TestContext helper) {
        VillagerEntity villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 400));
        helper.waitAndRun(5, () -> villager.addStatusEffect(new StatusEffectInstance(ContagionEffects.IMMUNITY, 100)));
        helper.waitAndRun(10, () -> {
            check(!villager.hasStatusEffect(ContagionEffects.INFECTION), "immunity did not cure the infection");
            villager.discard();
            helper.complete();
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void goldStreakedFleshResetsTimer(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 200));
        helper.runAtTick(60, () -> {
            check(infected(player).contagion_getInfectionTicks() < 160, "timer did not run");
            player.addStatusEffect(new StatusEffectInstance(ContagionEffects.RESET_INFECTION, 1));
        });
        helper.runAtTick(65, () -> {
            check(player.hasStatusEffect(ContagionEffects.INFECTION), "infection gone instead of reset");
            check(infected(player).contagion_getInfectionTicks() > 190, "timer not reset, ticks left: " + infected(player).contagion_getInfectionTicks());
            finish(helper, player);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void milkDoesNotCureByDefault(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 400));
        helper.waitAndRun(2, () -> {
            new ItemStack(Items.MILK_BUCKET).finishUsing(helper.getWorld(), player);
            check(player.hasStatusEffect(ContagionEffects.INFECTION), "milk cured the infection although disabled");
            finish(helper, player);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = OPTIONS)
    public static void milkCuresWhenEnabled(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 400));
        helper.waitAndRun(2, () -> {
            new ItemStack(Items.MILK_BUCKET).finishUsing(helper.getWorld(), player);
            check(!player.hasStatusEffect(ContagionEffects.INFECTION), "milk did not cure the infection");
            finish(helper, player);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = OPTIONS)
    public static void goldenAppleCuresWhenEnabled(TestContext helper) {
        ServerPlayerEntity player = survivalPlayer(helper, 2.5, 2.5);
        player.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 400));
        helper.waitAndRun(2, () -> {
            new ItemStack(Items.GOLDEN_APPLE).finishUsing(helper.getWorld(), player);
            check(!player.hasStatusEffect(ContagionEffects.INFECTION), "golden apple did not cure the infection");
            finish(helper, player);
        });
    }

    // ---------------------------------------------------------------- spreading

    @GameTest(templateName = TEMPLATE, batchId = OPTIONS)
    public static void infectedPlayerInfectsPlayer(TestContext helper) {
        ServerPlayerEntity attacker = survivalPlayer(helper, 2.5, 2.5);
        ServerPlayerEntity target = survivalPlayer(helper, 3.5, 2.5);
        attacker.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 400));
        helper.waitAndRun(2, () -> {
            attacker.attack(target);
            check(target.hasStatusEffect(ContagionEffects.INFECTION), "attacked player not infected");
            finish(helper, attacker, target);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = OPTIONS)
    public static void zombieInfectsVillagerWhenEnabled(TestContext helper) {
        VillagerEntity villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        ZombieEntity zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        check(zombie.tryAttack(villager), "zombie hit did not land");
        helper.waitAndRun(2, () -> {
            check(villager.hasStatusEffect(ContagionEffects.INFECTION), "villager not infected after zombie hit");
            villager.discard();
            helper.complete();
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = OPTIONS)
    public static void infectedPlayerInfectsVillagerWhenEnabled(TestContext helper) {
        ServerPlayerEntity attacker = survivalPlayer(helper, 2.5, 2.5);
        VillagerEntity villager = spawnStill(helper, EntityType.VILLAGER, 3.5, 2.5);
        attacker.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 400));
        helper.waitAndRun(2, () -> {
            attacker.attack(villager);
            check(villager.hasStatusEffect(ContagionEffects.INFECTION), "attacked villager not infected");
            villager.discard();
            finish(helper, attacker);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = AIRBORNE, tickLimit = 350)
    public static void infectiousZombieInfectsNearbyPlayerThroughTheAir(TestContext helper) {
        ZombieEntity zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        zombie.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTIOUS, 1000));
        // half a block away: 97.5 % chance per check (every 100 ticks), so 3 checks fail with p < 0.0001
        ServerPlayerEntity player = survivalPlayer(helper, 3.0, 2.5);
        helper.addInstantFinalTask(() -> {
            check(player.hasStatusEffect(ContagionEffects.INFECTION), "player next to an infectious zombie not infected");
            player.discard();
            zombie.discard();
        });
    }

    /** An infectious zombie that stays put. */
    private static ZombieEntity infectiousZombie(TestContext helper, double x, double z) {
        ZombieEntity zombie = spawnStill(helper, EntityType.ZOMBIE, x, z);
        zombie.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTIOUS, 1000));
        return zombie;
    }

    // ISSUE-001: allowAirborneInfectionForVillagers must also stop villagers from catching it ("transmit and receive")
    @GameTest(templateName = TEMPLATE, batchId = AIRBORNE, tickLimit = 400)
    public static void villagerNotInfectedThroughTheAirWhenDisabled(TestContext helper) {
        ZombieEntity zombie = infectiousZombie(helper, 3.5, 2.5);
        VillagerEntity villager = spawnStill(helper, EntityType.VILLAGER, 3.0, 2.5);
        helper.runAtTick(320, () -> { // at least 3 airborne checks
            check(!villager.hasStatusEffect(ContagionEffects.INFECTION), "villager infected through the air although disabled");
            villager.discard();
            zombie.discard();
            helper.complete();
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = AIRBORNE_VILLAGERS, tickLimit = 350)
    public static void villagerInfectedThroughTheAirWhenEnabled(TestContext helper) {
        ZombieEntity zombie = infectiousZombie(helper, 3.5, 2.5);
        VillagerEntity villager = spawnStill(helper, EntityType.VILLAGER, 3.0, 2.5);
        helper.addInstantFinalTask(() -> {
            check(villager.hasStatusEffect(ContagionEffects.INFECTION), "villager next to an infectious zombie not infected");
            villager.discard();
            zombie.discard();
        });
    }

    // ISSUE-002: players in creative or spectator mode must not catch the infection through the air
    @GameTest(templateName = TEMPLATE, batchId = AIRBORNE, tickLimit = 400)
    public static void creativePlayerNotInfectedThroughTheAir(TestContext helper) {
        airborneIgnoresPlayer(helper, GameMode.CREATIVE);
    }

    @GameTest(templateName = TEMPLATE, batchId = AIRBORNE, tickLimit = 400)
    public static void spectatorNotInfectedThroughTheAir(TestContext helper) {
        airborneIgnoresPlayer(helper, GameMode.SPECTATOR);
    }

    private static void airborneIgnoresPlayer(TestContext helper, GameMode gameType) {
        ZombieEntity zombie = infectiousZombie(helper, 3.5, 2.5);
        ServerPlayerEntity player = testPlayer(helper, 3.0, 2.5, gameType);
        helper.runAtTick(320, () -> {
            check(!player.hasStatusEffect(ContagionEffects.INFECTION), gameType + " player infected through the air");
            zombie.discard();
            finish(helper, player);
        });
    }

    // ISSUE-003: an infected player only spreads the infection with a hit that actually lands
    @GameTest(templateName = TEMPLATE, batchId = OPTIONS)
    public static void infectedPlayerDoesNotInfectWithPvpDisabled(TestContext helper) {
        ServerPlayerEntity attacker = survivalPlayer(helper, 2.5, 2.5);
        ServerPlayerEntity target = survivalPlayer(helper, 3.5, 2.5);
        attacker.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 400));
        helper.waitAndRun(2, () -> {
            helper.getWorld().getServer().setPvpEnabled(false);
            try {
                attacker.attack(target);
            } finally {
                helper.getWorld().getServer().setPvpEnabled(true);
            }
            check(!target.hasStatusEffect(ContagionEffects.INFECTION), "player infected although PvP is disabled");
            finish(helper, attacker, target);
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = OPTIONS)
    public static void infectedPlayerDoesNotInfectCreativePlayer(TestContext helper) {
        ServerPlayerEntity attacker = survivalPlayer(helper, 2.5, 2.5);
        ServerPlayerEntity target = testPlayer(helper, 3.5, 2.5, GameMode.CREATIVE);
        attacker.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 400));
        helper.waitAndRun(2, () -> {
            attacker.attack(target);
            check(!target.hasStatusEffect(ContagionEffects.INFECTION), "creative player infected by an attack");
            finish(helper, attacker, target);
        });
    }

    // ---------------------------------------------------------------- villagers

    // ISSUE-005: the conversion must keep trades, trading xp and name like the vanilla zombie conversion
    @GameTest(templateName = TEMPLATE, batchId = CORE, tickLimit = 100)
    public static void zombieVillagerKeepsTradesXpAndName(TestContext helper) {
        VillagerEntity villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.setVillagerData(villager.getVillagerData().withProfession(VillagerProfession.FARMER));
        villager.setExperience(10);
        villager.setCustomName(Text.literal("Bob"));
        check(!villager.getOffers().isEmpty(), "test villager has no trades");
        villager.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTION, 40));
        helper.addInstantFinalTask(() -> {
            helper.dontExpectEntity(EntityType.VILLAGER);
            helper.expectEntity(EntityType.ZOMBIE_VILLAGER);
            ZombieVillagerEntity zombie = helper.getWorld().getEntitiesByClass(ZombieVillagerEntity.class, villager.getBoundingBox().expand(4), e -> true).get(0);
            NbtCompound tag = zombie.writeNbt(new NbtCompound());
            check(tag.getInt("Xp") == 10, "trading xp not kept: " + tag.getInt("Xp"));
            check(tag.contains("Offers"), "trades not kept");
            check(zombie.hasCustomName() && "Bob".equals(zombie.getCustomName().getString()), "name not kept");
            check(!zombie.canImmediatelyDespawn(1000), "zombie villager of a traded villager would despawn");
            zombie.discard();
        });
    }

    // ISSUE-004: villagers must flee from the infectious entity itself (not from themselves)
    @GameTest(templateName = TEMPLATE, batchId = CORE, tickLimit = 100)
    public static void villagerSeesInfectiousVillagerAsHostile(TestContext helper) {
        VillagerEntity infectious = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        infectious.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTIOUS, 1000));
        VillagerEntity healthy = helper.spawnEntity(EntityType.VILLAGER, new Vec3d(4.5, FLOOR_TOP, 4.5));
        helper.addInstantFinalTask(() -> {
            check(healthy.getBrain().getOptionalMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null) == infectious,
                    "healthy villager does not see the infectious villager as hostile");
            healthy.discard();
            infectious.discard();
        });
    }

    @GameTest(templateName = TEMPLATE, batchId = CORE, tickLimit = 120)
    public static void infectiousVillagerDoesNotFleeFromItself(TestContext helper) {
        VillagerEntity villager = helper.spawnEntity(EntityType.VILLAGER, new Vec3d(3.5, FLOOR_TOP, 3.5));
        villager.addStatusEffect(new StatusEffectInstance(ContagionEffects.INFECTIOUS, 1000));
        helper.runAtEveryTick(() -> {
            if (!villager.isRemoved() && villager.getBrain().getOptionalMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null) == villager) {
                throw new GameTestException("infectious villager is its own hostile");
            }
        });
        helper.runAtTick(100, () -> {
            villager.discard();
            helper.complete();
        });
    }

    // ISSUE-014: immunity must protect villagers from zombie infection too
    @GameTest(templateName = TEMPLATE, batchId = OPTIONS)
    public static void immunityBlocksZombieInfectionOfVillager(TestContext helper) {
        VillagerEntity villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.addStatusEffect(new StatusEffectInstance(ContagionEffects.IMMUNITY, 200));
        ZombieEntity zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        check(zombie.tryAttack(villager), "zombie hit did not land");
        // checked right away: the immunity effect would also cure it one tick later
        check(!villager.hasStatusEffect(ContagionEffects.INFECTION), "immune villager got infected");
        villager.discard();
        helper.complete();
    }

    // ---------------------------------------------------------------- infection chance

    @GameTest(templateName = TEMPLATE, batchId = CORE)
    public static void protectionFormula(TestContext helper) {
        // protection = 100 - base, + 3 per armor point if enabled, at most 100 - minimum
        check(InfectionHelper.protection(80, 10, true, 0) == 20, "no armor");
        check(InfectionHelper.protection(80, 10, true, 20) == 80, "full diamond (20 armor points)");
        check(InfectionHelper.protection(80, 10, true, 30) == 90, "capped by the minimum chance");
        check(InfectionHelper.protection(80, 10, false, 20) == 20, "armor ignored when disabled");
        check(InfectionHelper.protection(100, 10, true, 0) == 0, "base 100 % means no protection");
        helper.complete();
    }
}
