package net.petemc.contagion;

import com.mojang.logging.LogUtils;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.petemc.contagion.client.ProtectionHudOverlay;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.damage_type.ContagionDamageTypes;
import net.petemc.contagion.data.DataGenerators;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.item.ContagionCreativeModeTabs;
import net.petemc.contagion.item.ContagionItems;
import net.petemc.contagion.loot.ContagionLootModifiers;
import net.petemc.contagion.potion.ContagionPotions;
import net.petemc.contagion.sound.ContagionSounds;
import net.petemc.contagion.util.ModCompatibility;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(Contagion.MOD_ID)
public class Contagion {
	public static final String MOD_ID = "contagion";
	public static final String MOD_NAME = "Contagion";
	public static final Logger LOGGER = LogUtils.getLogger();

	public Contagion(IEventBus modEventBus, ModContainer modContainer) {
		// Register the commonSetup method for modloading
		modEventBus.addListener(this::commonSetup);

		ContagionEffects.register(modEventBus);
		ContagionItems.register(modEventBus);
		ContagionCreativeModeTabs.register(modEventBus);
		ContagionSounds.register(modEventBus);
		ContagionDamageTypes.registerDamageTypes();
		ContagionPotions.register(modEventBus);
		ContagionLootModifiers.LOOT_MODIFIERS.register(modEventBus);

		modEventBus.addListener(DataGenerators::gatherData);

		ModCompatibility.init();

		// Register our mod's ModConfigSpec so that FML can create and load the config file for us
		modContainer.registerConfig(ModConfig.Type.SERVER, MainConfig.SPEC_SERVER);
		modContainer.registerConfig(ModConfig.Type.CLIENT, MainConfig.SPEC_CLIENT);
	}

	// common setup
	private void commonSetup(final FMLCommonSetupEvent event) {
		LOGGER.info("Initializing the {} Mod", MOD_NAME);
	}

	// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
	@EventBusSubscriber(modid = MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
	public static class ClientModEvents {
		@SubscribeEvent
		public static void onClientSetup(FMLClientSetupEvent event) {
			ProtectionHudOverlay.init();
		}
	}
}
