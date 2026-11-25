package net.petemc.contagion;

import com.mojang.logging.LogUtils;

import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.damage_type.ContagionDamageTypes;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.item.ContagionCreativeModeTabs;
import net.petemc.contagion.item.ContagionItems;
import net.petemc.contagion.loot.ContagionLootModifiers;
import net.petemc.contagion.network.ContagionNetworkMessages;
import net.petemc.contagion.potion.ContagionPotions;
import net.petemc.contagion.sound.ContagionSounds;
import net.petemc.contagion.util.ModCompatibility;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(Contagion.MOD_ID)
public class Contagion {
	public static final String MOD_ID = "contagion";
	public static final String MOD_NAME = "Contagion";
	public static final Logger LOGGER = LogUtils.getLogger();

	public Contagion() {
		IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

		// Register the commonSetup method for modloading
		modEventBus.addListener(this::commonSetup);

		ContagionEffects.register(modEventBus);
		ContagionItems.register(modEventBus);
		ContagionCreativeModeTabs.register(modEventBus);
		ContagionSounds.register(modEventBus);
		ContagionDamageTypes.registerDamageTypes();
		ContagionPotions.register(modEventBus);
		ContagionLootModifiers.register(modEventBus);

		ModCompatibility.init();

		// Register our mod's ModConfigSpec so that FML can create and load the config file for us
		ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, MainConfig.SPEC_SERVER);
		ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, MainConfig.SPEC_CLIENT);
	}

	// common setup
	private void commonSetup(final FMLCommonSetupEvent event) {
		LOGGER.info("Initializing the {} Mod", MOD_NAME);
		event.enqueueWork(ContagionNetworkMessages::register);
		// The vanilla mix list is a plain ArrayList and common setup runs in parallel with other mods:
		// add the mixes on the main thread.
		event.enqueueWork(() -> {
			PotionBrewing.addMix(Potions.AWKWARD, ContagionItems.GOLD_STREAKED_FLESH.get(), ContagionPotions.CURE_POTION.get());
			PotionBrewing.addMix(ContagionPotions.CURE_POTION.get(), Items.REDSTONE, ContagionPotions.LONG_CURE_POTION.get());
		});
	}
}
