package net.petemc.contagion.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.Services;
import net.minecraft.server.players.GameProfileCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.core.NonNullList;
import net.petemc.contagion.item.ContagionCreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.config.ModConfigEvent;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.petemc.contagion.Contagion;
import net.petemc.contagion.casts.InfectedEntity;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.damage_type.ContagionDamageSources;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.infection.InfectionHelper;
import net.petemc.contagion.item.ContagionItems;
import net.petemc.contagion.potion.ContagionPotions;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * Headless tests for the core mechanics (run with {@code mcgradle runGameTestServer}).
 * Tests of one batch run at the same time, config overrides are set per batch.
 */
@GameTestHolder(Contagion.MOD_ID)
@PrefixGameTestTemplate(false)
public class ContagionGameTests {
    private static final String TEMPLATE = "platform";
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
    /** Network channel of each test player, to look at the packets the server sends. */
    private static final Map<ServerPlayer, EmbeddedChannel> CHANNELS = new WeakHashMap<>();

    // ---------------------------------------------------------------- batch setup

    private static void commonSetup(ServerLevel level) {
        level.getServer().setDifficulty(Difficulty.NORMAL, true);
        level.getServer().setPvpAllowed(true);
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

    @BeforeBatch(batch = CORE)
    public static void beforeCore(ServerLevel level) {
        commonSetup(level);
    }

    @AfterBatch(batch = CORE)
    public static void afterCore(ServerLevel level) {
        TestConfig.restore();
    }

    @BeforeBatch(batch = OPTIONS)
    public static void beforeOptions(ServerLevel level) {
        commonSetup(level);
        TestConfig.set("milkCuresInfection", true);
        TestConfig.set("goldenAppleCuresInfection", true);
        TestConfig.set("allowPlayersToInfectPlayers", true);
        TestConfig.set("allowPlayersToInfectVillagers", true);
        TestConfig.set("allowZombiesToInfectVillagers", true);
    }

    @AfterBatch(batch = OPTIONS)
    public static void afterOptions(ServerLevel level) {
        TestConfig.restore();
    }

    @BeforeBatch(batch = AIRBORNE)
    public static void beforeAirborne(ServerLevel level) {
        commonSetup(level);
        TestConfig.set("enableAirborneInfection", true);
        TestConfig.set("airborneMaxChance", 100);
        TestConfig.set("allowAirborneInfectionForVillagers", false);
    }

    @AfterBatch(batch = AIRBORNE)
    public static void afterAirborne(ServerLevel level) {
        TestConfig.restore();
    }

    @BeforeBatch(batch = AIRBORNE_VILLAGERS)
    public static void beforeAirborneVillagers(ServerLevel level) {
        commonSetup(level);
        TestConfig.set("enableAirborneInfection", true);
        TestConfig.set("airborneMaxChance", 100);
        TestConfig.set("allowAirborneInfectionForVillagers", true);
    }

    @AfterBatch(batch = AIRBORNE_VILLAGERS)
    public static void afterAirborneVillagers(ServerLevel level) {
        TestConfig.restore();
    }

    @BeforeBatch(batch = NO_TOTEM)
    public static void beforeNoTotem(ServerLevel level) {
        commonSetup(level);
        TestConfig.set("totemPreventsDyingFromInfection", false);
    }

    @AfterBatch(batch = NO_TOTEM)
    public static void afterNoTotem(ServerLevel level) {
        TestConfig.restore();
    }

    /** Own batch: the simulated config reload reads all values from the config file again. */
    @BeforeBatch(batch = HUD_SYNC)
    public static void beforeHudSync(ServerLevel level) {
        commonSetup(level);
    }

    @AfterBatch(batch = HUD_SYNC)
    public static void afterHudSync(ServerLevel level) {
        TestConfig.restore();
    }

    // ---------------------------------------------------------------- helpers

    /**
     * Survival server player in the test level. Like {@code GameTestHelper.makeMockServerPlayerInLevel()},
     * but with an embedded Netty channel: in 1.20.1 the vanilla helper creates a connection without a channel,
     * and the first packet sent to the player (e.g. our HUD sync on join) crashes the test.
 * The player is not ticked by the server either (that happens via the connection), so the test ticks it.
     */
    private static ServerPlayer survivalPlayer(GameTestHelper helper, double x, double z) {
        return testPlayer(helper, x, z, GameType.SURVIVAL);
    }

    private static ServerPlayer testPlayer(GameTestHelper helper, double x, double z, GameType gameType) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "test-player"), null);
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection); // fires channelActive, which sets the connection's channel
        CHANNELS.put(player, channel);
        ensureProfileCache(level.getServer());
        level.getServer().getPlayerList().placeNewPlayer(connection, player);
        player.setGameMode(gameType);
        clearSpawnProtection(player);
        // Server players are ticked through their network connection, which is not registered here.
        helper.onEachTick(() -> {
            if (!player.isRemoved()) player.doTick();
        });
        Vec3 pos = helper.absoluteVec(new Vec3(x, FLOOR_TOP, z));
        player.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    /**
     * The 1.19.2 GameTest server has no GameProfileCache, and PlayerList.placeNewPlayer does not handle that yet
     * (NullPointerException). Gives the server one, stored in a temporary file.
     */
    private static void ensureProfileCache(MinecraftServer server) {
        if (server.getProfileCache() != null) return;
        try {
            Field f = MinecraftServer.class.getDeclaredField("services");
            f.setAccessible(true);
            Services services = (Services) f.get(server);
            File file = File.createTempFile("contagion-gametest-usercache", ".json");
            file.deleteOnExit();
            f.set(server, new Services(services.sessionService(), services.serviceSignatureValidator(),
                    services.profileRepository(), new GameProfileCache(services.profileRepository(), file)));
        } catch (ReflectiveOperationException | IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** A freshly joined player ignores damage for 60 ticks; tests need it vulnerable right away. */
    private static void clearSpawnProtection(ServerPlayer player) {
        try {
            Field f = ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");
            f.setAccessible(true);
            f.setInt(player, 0);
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
        return source != null && source == ContagionDamageSources.INFECTION;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new GameTestAssertException(message);
    }

    private static void finish(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer p : players) p.discard();
        helper.succeed();
    }

    // ---------------------------------------------------------------- infection sources

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void zombieHitInfectsPlayer(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        Zombie zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        check(zombie.doHurtTarget(player), "zombie hit did not land");
        helper.runAfterDelay(2, () -> {
            check(player.hasEffect(ContagionEffects.INFECTION.get()), "player not infected after zombie hit");
            check(infected(player).contagion_isPlayerInfected(), "infection state not initialised");
            finish(helper, player);
        });
    }

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void zoglinHitInfectsPlayer(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        Zoglin zoglin = spawnStill(helper, EntityType.ZOGLIN, 3.5, 2.5);
        check(zoglin.doHurtTarget(player), "zoglin hit did not land");
        helper.runAfterDelay(2, () -> {
            check(player.hasEffect(ContagionEffects.INFECTION.get()), "player not infected after zoglin hit");
            finish(helper, player);
        });
    }

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void immunityBlocksZombieInfection(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.IMMUNITY.get(), 200));
        Zombie zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        check(zombie.doHurtTarget(player), "zombie hit did not land");
        helper.runAfterDelay(2, () -> {
            check(!player.hasEffect(ContagionEffects.INFECTION.get()), "immune player got infected");
            finish(helper, player);
        });
    }

    // ---------------------------------------------------------------- HUD

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void hudOffsetMayBeNegative(GameTestHelper helper) {
        for (String key : new String[]{"deltaX", "deltaY"}) {
            ForgeConfigSpec.ValueSpec spec = MainConfig.SPEC_CLIENT.getSpec().get(key);
            check(spec.test(-50), key + " does not accept negative values");
            check(spec.test(50), key + " does not accept positive values");
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = HUD_SYNC)
    public static void hudInfoIsResentAfterServerConfigReload(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        EmbeddedChannel channel = CHANNELS.get(player);
        helper.runAfterDelay(2, () -> {
            check(hudPacket(channel) != null, "no HUD values sent on join");
            ModConfig serverConfig = ConfigTracker.INSTANCE.configSets().get(ModConfig.Type.SERVER).stream()
                    .filter(c -> c.getSpec() == MainConfig.SPEC_SERVER).findFirst().orElseThrow();
            try {
                Method onLoad = MainConfig.class.getDeclaredMethod("onLoad", ModConfigEvent.class);
                onLoad.setAccessible(true);
                onLoad.invoke(null, new ModConfigEvent.Reloading(serverConfig));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        helper.runAfterDelay(4, () -> {
            FriendlyByteBuf data = hudPacket(channel);
            check(data != null, "HUD values not sent again after the server config was reloaded");
            data.readUnsignedByte(); // message index of the channel
            int base = data.readInt();
            int min = data.readInt();
            boolean armor = data.readBoolean();
            check(base == MainConfig.getBaseInfectionChance() && min == MainConfig.getMinimumInfectionChance()
                    && armor == MainConfig.isArmorLowersInfectionChance(), "wrong values sent: " + base + ", " + min + ", " + armor);
            finish(helper, player);
        });
    }

    /** Takes all packets the server sent to the player so far and returns the data of the last HUD packet. */
    private static FriendlyByteBuf hudPacket(EmbeddedChannel channel) {
        ResourceLocation id = new ResourceLocation(Contagion.MOD_ID, "messages");
        FriendlyByteBuf last = null;
        Object msg;
        while ((msg = channel.readOutbound()) != null) {
            if (msg instanceof ClientboundCustomPayloadPacket packet && packet.getIdentifier().equals(id)) {
                last = new FriendlyByteBuf(packet.getData().copy());
            }
        }
        return last;
    }

    // ---------------------------------------------------------------- course of the infection

    @GameTest(template = TEMPLATE, batch = CORE, timeoutTicks = 100)
    public static void infectionTimerKillsPlayer(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 40));
        helper.succeedWhen(() -> {
            check(player.isDeadOrDying(), "player still alive after the infection timer ran out");
            check(infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag not set");
            check(killedByInfection(player), "player did not die from the infection damage type");
            player.discard();
        });
    }

    @GameTest(template = TEMPLATE, batch = CORE, timeoutTicks = 100)
    public static void totemSavesPlayerFromInfection(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 40));
        helper.runAtTickTime(60, () -> {
            check(player.isAlive(), "player died although holding a totem");
            check(player.getMainHandItem().isEmpty(), "totem was not used");
            check(!player.hasEffect(ContagionEffects.INFECTION.get()), "infection still active after the totem");
            // a later death from another cause must not count as death by infection
            check(!infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag set although the totem saved the player");
            finish(helper, player);
        });
    }

    @GameTest(template = TEMPLATE, batch = CORE, timeoutTicks = 100)
    public static void creativePlayerDoesNotDieFromInfection(GameTestHelper helper) {
        infectionEndsWithoutDeath(helper, GameType.CREATIVE);
    }

    @GameTest(template = TEMPLATE, batch = NO_TOTEM, timeoutTicks = 100)
    public static void creativePlayerDoesNotDieWithTotemOptionOff(GameTestHelper helper) {
        infectionEndsWithoutDeath(helper, GameType.CREATIVE);
    }

    @GameTest(template = TEMPLATE, batch = CORE, timeoutTicks = 100)
    public static void spectatorDoesNotDieFromInfection(GameTestHelper helper) {
        infectionEndsWithoutDeath(helper, GameType.SPECTATOR);
    }

    private static void infectionEndsWithoutDeath(GameTestHelper helper, GameType gameType) {
        ServerPlayer player = testPlayer(helper, 2.5, 2.5, gameType);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 40));
        helper.runAtTickTime(60, () -> {
            check(player.isAlive(), gameType + " player died from the infection");
            check(player.getHealth() == player.getMaxHealth(), gameType + " player lost health: " + player.getHealth());
            check(!player.hasEffect(ContagionEffects.INFECTION.get()), "infection did not end");
            check(!infected(player).contagion_playerDiedFromInfection(), "died-from-infection flag set although the player survived");
            finish(helper, player);
        });
    }

    @GameTest(template = TEMPLATE, batch = NO_TOTEM, timeoutTicks = 100)
    public static void totemDoesNotSaveWhenDisabled(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 40));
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

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void contagiousFleshInfects(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        eat(helper, player, ContagionItems.CONTAGIOUS_FLESH.get());
        helper.runAfterDelay(2, () -> {
            check(player.hasEffect(ContagionEffects.INFECTION.get()), "eating contagious flesh did not infect");
            check(infected(player).contagion_isPlayerInfected(), "infection state not initialised");
            finish(helper, player);
        });
    }

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void contagiousFleshDoesNotExtendInfection(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 400));
        helper.runAtTickTime(40, () -> eat(helper, player, ContagionItems.CONTAGIOUS_FLESH.get()));
        helper.runAtTickTime(45, () -> {
            MobEffectInstance infection = player.getEffect(ContagionEffects.INFECTION.get());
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

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void infectiousPhaseStartsAtFortyPercent(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 100));
        // infectious once at most 60 % of the timer are left, i.e. after 40 of 100 ticks
        helper.runAtTickTime(30, () -> check(!villager.hasEffect(ContagionEffects.INFECTIOUS.get()), "infectious too early"));
        helper.runAtTickTime(50, () -> {
            check(villager.hasEffect(ContagionEffects.INFECTIOUS.get()), "not infectious after 50 % of the timer");
            villager.discard();
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = CORE, timeoutTicks = 100)
    public static void infectedVillagerTurnsIntoZombieVillager(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.FARMER));
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 40));
        helper.succeedWhen(() -> {
            helper.assertEntityNotPresent(EntityType.VILLAGER);
            helper.assertEntityPresent(EntityType.ZOMBIE_VILLAGER);
            ZombieVillager zombie = helper.getLevel().getEntitiesOfClass(ZombieVillager.class, villager.getBoundingBox().inflate(4)).get(0);
            check(zombie.getVillagerData().getProfession() == VillagerProfession.FARMER, "profession not kept");
            zombie.discard();
        });
    }

    // ---------------------------------------------------------------- cures

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void curePotionCanBeBrewed(GameTestHelper helper) {
        ItemStack awkward = PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.AWKWARD);
        ItemStack cure = BrewingRecipeRegistry.getOutput(awkward, new ItemStack(ContagionItems.GOLD_STREAKED_FLESH.get()));
        check(PotionUtils.getPotion(cure) == ContagionPotions.CURE_POTION.get(), "awkward potion + gold streaked flesh does not brew the cure potion");
        ItemStack longCure = BrewingRecipeRegistry.getOutput(cure, new ItemStack(Items.REDSTONE));
        check(PotionUtils.getPotion(longCure) == ContagionPotions.LONG_CURE_POTION.get(), "cure potion + redstone does not brew the long cure potion");
        helper.succeed();
    }

    /** Like the other versions: the three flesh items, then cure and long cure potion (normal, lingering, splash). */
    @GameTest(template = TEMPLATE, batch = CORE)
    public static void creativeTabShowsFleshAndCurePotions(GameTestHelper helper) {
        NonNullList<ItemStack> items = NonNullList.create();
        ContagionCreativeModeTabs.CONTAGION_CREATIVE_MODE_TAB.fillItemList(items);
        check(items.size() == 9, "expected 9 items in the creative tab, found " + items.size() + ": " + items);
        check(items.get(0).is(ContagionItems.CONTAGIOUS_FLESH.get()) && items.get(1).is(ContagionItems.HEAT_TREATED_FLESH.get())
                && items.get(2).is(ContagionItems.GOLD_STREAKED_FLESH.get()), "flesh items missing or in the wrong order: " + items);
        Item[] potionItems = {Items.POTION, Items.LINGERING_POTION, Items.SPLASH_POTION};
        for (int i = 0; i < 6; i++) {
            ItemStack stack = items.get(3 + i);
            Potion expected = i < 3 ? ContagionPotions.CURE_POTION.get() : ContagionPotions.LONG_CURE_POTION.get();
            check(stack.is(potionItems[i % 3]) && PotionUtils.getPotion(stack) == expected, "wrong potion at " + (3 + i) + ": " + stack);
        }
        helper.succeed();
    }

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void curePotionDurationFollowsConfig(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        int configured = MainConfig.getImmunityDuration();
        try {
            // first longer, then shorter: a config reload with a smaller value must shorten the potions too
            ContagionPotions.setImmunityDuration(configured + 100);
            ContagionPotions.setImmunityDuration(30);
            check(drinkAndGetImmunity(helper, player, ContagionPotions.CURE_POTION.get()) == 30 * 20, "cure potion does not last 30 s");
            player.removeEffect(ContagionEffects.IMMUNITY.get());
            check(drinkAndGetImmunity(helper, player, ContagionPotions.LONG_CURE_POTION.get()) == 30 * 20 * 3, "long cure potion does not last 90 s");
        } finally {
            ContagionPotions.setImmunityDuration(configured);
        }
        finish(helper, player);
    }

    private static int drinkAndGetImmunity(GameTestHelper helper, ServerPlayer player, Potion potion) {
        PotionUtils.setPotion(new ItemStack(Items.POTION), potion).finishUsingItem(helper.getLevel(), player);
        MobEffectInstance immunity = player.getEffect(ContagionEffects.IMMUNITY.get());
        return immunity == null ? -1 : immunity.getDuration();
    }

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void immunityCuresInfection(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 400));
        helper.runAfterDelay(5, () -> villager.addEffect(new MobEffectInstance(ContagionEffects.IMMUNITY.get(), 100)));
        helper.runAfterDelay(10, () -> {
            check(!villager.hasEffect(ContagionEffects.INFECTION.get()), "immunity did not cure the infection");
            villager.discard();
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void goldStreakedFleshResetsTimer(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 200));
        helper.runAtTickTime(60, () -> {
            check(infected(player).contagion_getInfectionTicks() < 160, "timer did not run");
            player.addEffect(new MobEffectInstance(ContagionEffects.RESET_INFECTION.get(), 1));
        });
        helper.runAtTickTime(65, () -> {
            check(player.hasEffect(ContagionEffects.INFECTION.get()), "infection gone instead of reset");
            check(infected(player).contagion_getInfectionTicks() > 190, "timer not reset, ticks left: " + infected(player).contagion_getInfectionTicks());
            finish(helper, player);
        });
    }

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void milkDoesNotCureByDefault(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 400));
        helper.runAfterDelay(2, () -> {
            player.curePotionEffects(new ItemStack(Items.MILK_BUCKET));
            check(player.hasEffect(ContagionEffects.INFECTION.get()), "milk cured the infection although disabled");
            finish(helper, player);
        });
    }

    @GameTest(template = TEMPLATE, batch = OPTIONS)
    public static void milkCuresWhenEnabled(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 400));
        helper.runAfterDelay(2, () -> {
            player.curePotionEffects(new ItemStack(Items.MILK_BUCKET));
            check(!player.hasEffect(ContagionEffects.INFECTION.get()), "milk did not cure the infection");
            finish(helper, player);
        });
    }

    @GameTest(template = TEMPLATE, batch = OPTIONS)
    public static void goldenAppleCuresWhenEnabled(GameTestHelper helper) {
        ServerPlayer player = survivalPlayer(helper, 2.5, 2.5);
        player.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 400));
        helper.runAfterDelay(2, () -> {
            ForgeEventFactory.onItemUseFinish(player, new ItemStack(Items.GOLDEN_APPLE), 0, ItemStack.EMPTY);
            check(!player.hasEffect(ContagionEffects.INFECTION.get()), "golden apple did not cure the infection");
            finish(helper, player);
        });
    }

    // ---------------------------------------------------------------- spreading

    @GameTest(template = TEMPLATE, batch = OPTIONS)
    public static void infectedPlayerInfectsPlayer(GameTestHelper helper) {
        ServerPlayer attacker = survivalPlayer(helper, 2.5, 2.5);
        ServerPlayer target = survivalPlayer(helper, 3.5, 2.5);
        attacker.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 400));
        helper.runAfterDelay(2, () -> {
            attacker.attack(target);
            check(target.hasEffect(ContagionEffects.INFECTION.get()), "attacked player not infected");
            finish(helper, attacker, target);
        });
    }

    @GameTest(template = TEMPLATE, batch = OPTIONS)
    public static void zombieInfectsVillagerWhenEnabled(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        Zombie zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        check(zombie.doHurtTarget(villager), "zombie hit did not land");
        helper.runAfterDelay(2, () -> {
            check(villager.hasEffect(ContagionEffects.INFECTION.get()), "villager not infected after zombie hit");
            villager.discard();
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = OPTIONS)
    public static void infectedPlayerInfectsVillagerWhenEnabled(GameTestHelper helper) {
        ServerPlayer attacker = survivalPlayer(helper, 2.5, 2.5);
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 3.5, 2.5);
        attacker.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 400));
        helper.runAfterDelay(2, () -> {
            attacker.attack(villager);
            check(villager.hasEffect(ContagionEffects.INFECTION.get()), "attacked villager not infected");
            villager.discard();
            finish(helper, attacker);
        });
    }

    @GameTest(template = TEMPLATE, batch = AIRBORNE, timeoutTicks = 350)
    public static void infectiousZombieInfectsNearbyPlayerThroughTheAir(GameTestHelper helper) {
        Zombie zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        zombie.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS.get(), 1000));
        // half a block away: 97.5 % chance per check (every 100 ticks), so 3 checks fail with p < 0.0001
        ServerPlayer player = survivalPlayer(helper, 3.0, 2.5);
        helper.succeedWhen(() -> {
            check(player.hasEffect(ContagionEffects.INFECTION.get()), "player next to an infectious zombie not infected");
            player.discard();
            zombie.discard();
        });
    }

    /** An infectious zombie that stays put. */
    private static Zombie infectiousZombie(GameTestHelper helper, double x, double z) {
        Zombie zombie = spawnStill(helper, EntityType.ZOMBIE, x, z);
        zombie.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS.get(), 1000));
        return zombie;
    }

    // ISSUE-001: allowAirborneInfectionForVillagers must also stop villagers from catching it ("transmit and receive")
    @GameTest(template = TEMPLATE, batch = AIRBORNE, timeoutTicks = 400)
    public static void villagerNotInfectedThroughTheAirWhenDisabled(GameTestHelper helper) {
        Zombie zombie = infectiousZombie(helper, 3.5, 2.5);
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 3.0, 2.5);
        helper.runAtTickTime(320, () -> { // at least 3 airborne checks
            check(!villager.hasEffect(ContagionEffects.INFECTION.get()), "villager infected through the air although disabled");
            villager.discard();
            zombie.discard();
            helper.succeed();
        });
    }

    @GameTest(template = TEMPLATE, batch = AIRBORNE_VILLAGERS, timeoutTicks = 350)
    public static void villagerInfectedThroughTheAirWhenEnabled(GameTestHelper helper) {
        Zombie zombie = infectiousZombie(helper, 3.5, 2.5);
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 3.0, 2.5);
        helper.succeedWhen(() -> {
            check(villager.hasEffect(ContagionEffects.INFECTION.get()), "villager next to an infectious zombie not infected");
            villager.discard();
            zombie.discard();
        });
    }

    // ISSUE-002: players in creative or spectator mode must not catch the infection through the air
    @GameTest(template = TEMPLATE, batch = AIRBORNE, timeoutTicks = 400)
    public static void creativePlayerNotInfectedThroughTheAir(GameTestHelper helper) {
        airborneIgnoresPlayer(helper, GameType.CREATIVE);
    }

    @GameTest(template = TEMPLATE, batch = AIRBORNE, timeoutTicks = 400)
    public static void spectatorNotInfectedThroughTheAir(GameTestHelper helper) {
        airborneIgnoresPlayer(helper, GameType.SPECTATOR);
    }

    private static void airborneIgnoresPlayer(GameTestHelper helper, GameType gameType) {
        Zombie zombie = infectiousZombie(helper, 3.5, 2.5);
        ServerPlayer player = testPlayer(helper, 3.0, 2.5, gameType);
        helper.runAtTickTime(320, () -> {
            check(!player.hasEffect(ContagionEffects.INFECTION.get()), gameType + " player infected through the air");
            zombie.discard();
            finish(helper, player);
        });
    }

    // ISSUE-003: an infected player only spreads the infection with a hit that actually lands
    @GameTest(template = TEMPLATE, batch = OPTIONS)
    public static void infectedPlayerDoesNotInfectWithPvpDisabled(GameTestHelper helper) {
        ServerPlayer attacker = survivalPlayer(helper, 2.5, 2.5);
        ServerPlayer target = survivalPlayer(helper, 3.5, 2.5);
        attacker.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 400));
        helper.runAfterDelay(2, () -> {
            helper.getLevel().getServer().setPvpAllowed(false);
            try {
                attacker.attack(target);
            } finally {
                helper.getLevel().getServer().setPvpAllowed(true);
            }
            check(!target.hasEffect(ContagionEffects.INFECTION.get()), "player infected although PvP is disabled");
            finish(helper, attacker, target);
        });
    }

    @GameTest(template = TEMPLATE, batch = OPTIONS)
    public static void infectedPlayerDoesNotInfectCreativePlayer(GameTestHelper helper) {
        ServerPlayer attacker = survivalPlayer(helper, 2.5, 2.5);
        ServerPlayer target = testPlayer(helper, 3.5, 2.5, GameType.CREATIVE);
        attacker.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 400));
        helper.runAfterDelay(2, () -> {
            attacker.attack(target);
            check(!target.hasEffect(ContagionEffects.INFECTION.get()), "creative player infected by an attack");
            finish(helper, attacker, target);
        });
    }

    // ---------------------------------------------------------------- villagers

    // ISSUE-005: the conversion must keep trades, trading xp and name like the vanilla zombie conversion
    @GameTest(template = TEMPLATE, batch = CORE, timeoutTicks = 100)
    public static void zombieVillagerKeepsTradesXpAndName(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.setVillagerData(villager.getVillagerData().setProfession(VillagerProfession.FARMER));
        villager.setVillagerXp(10);
        villager.setCustomName(Component.literal("Bob"));
        check(!villager.getOffers().isEmpty(), "test villager has no trades");
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTION.get(), 40));
        helper.succeedWhen(() -> {
            helper.assertEntityNotPresent(EntityType.VILLAGER);
            helper.assertEntityPresent(EntityType.ZOMBIE_VILLAGER);
            ZombieVillager zombie = helper.getLevel().getEntitiesOfClass(ZombieVillager.class, villager.getBoundingBox().inflate(4)).get(0);
            CompoundTag tag = zombie.saveWithoutId(new CompoundTag());
            check(tag.getInt("Xp") == 10, "trading xp not kept: " + tag.getInt("Xp"));
            check(tag.contains("Offers"), "trades not kept");
            check(zombie.hasCustomName() && "Bob".equals(zombie.getCustomName().getString()), "name not kept");
            check(!zombie.removeWhenFarAway(1000), "zombie villager of a traded villager would despawn");
            zombie.discard();
        });
    }

    // ISSUE-004: villagers must flee from the infectious entity itself (not from themselves)
    @GameTest(template = TEMPLATE, batch = CORE, timeoutTicks = 100)
    public static void villagerSeesInfectiousVillagerAsHostile(GameTestHelper helper) {
        Villager infectious = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        infectious.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS.get(), 1000));
        Villager healthy = helper.spawn(EntityType.VILLAGER, new Vec3(4.5, FLOOR_TOP, 4.5));
        helper.succeedWhen(() -> {
            check(healthy.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null) == infectious,
                    "healthy villager does not see the infectious villager as hostile");
            healthy.discard();
            infectious.discard();
        });
    }

    @GameTest(template = TEMPLATE, batch = CORE, timeoutTicks = 120)
    public static void infectiousVillagerDoesNotFleeFromItself(GameTestHelper helper) {
        Villager villager = helper.spawn(EntityType.VILLAGER, new Vec3(3.5, FLOOR_TOP, 3.5));
        villager.addEffect(new MobEffectInstance(ContagionEffects.INFECTIOUS.get(), 1000));
        helper.onEachTick(() -> {
            if (!villager.isRemoved() && villager.getBrain().getMemory(MemoryModuleType.NEAREST_HOSTILE).orElse(null) == villager) {
                throw new GameTestAssertException("infectious villager is its own hostile");
            }
        });
        helper.runAtTickTime(100, () -> {
            villager.discard();
            helper.succeed();
        });
    }

    // ISSUE-014: immunity must protect villagers from zombie infection too
    @GameTest(template = TEMPLATE, batch = OPTIONS)
    public static void immunityBlocksZombieInfectionOfVillager(GameTestHelper helper) {
        Villager villager = spawnStill(helper, EntityType.VILLAGER, 2.5, 2.5);
        villager.addEffect(new MobEffectInstance(ContagionEffects.IMMUNITY.get(), 200));
        Zombie zombie = spawnStill(helper, EntityType.ZOMBIE, 3.5, 2.5);
        check(zombie.doHurtTarget(villager), "zombie hit did not land");
        // checked right away: the immunity effect would also cure it one tick later
        check(!villager.hasEffect(ContagionEffects.INFECTION.get()), "immune villager got infected");
        villager.discard();
        helper.succeed();
    }

    // ---------------------------------------------------------------- infection chance

    @GameTest(template = TEMPLATE, batch = CORE)
    public static void protectionFormula(GameTestHelper helper) {
        // protection = 100 - base, + 3 per armor point if enabled, at most 100 - minimum
        check(InfectionHelper.protection(80, 10, true, 0) == 20, "no armor");
        check(InfectionHelper.protection(80, 10, true, 20) == 80, "full diamond (20 armor points)");
        check(InfectionHelper.protection(80, 10, true, 30) == 90, "capped by the minimum chance");
        check(InfectionHelper.protection(80, 10, false, 20) == 20, "armor ignored when disabled");
        check(InfectionHelper.protection(100, 10, true, 0) == 0, "base 100 % means no protection");
        helper.succeed();
    }
}
