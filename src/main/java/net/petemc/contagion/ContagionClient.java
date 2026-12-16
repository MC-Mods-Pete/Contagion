package net.petemc.contagion;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// Only loaded on the client.
@Mod(value = Contagion.MOD_ID, dist = Dist.CLIENT)
public class ContagionClient {
    public ContagionClient(ModContainer modContainer) {
        // Config screen in the mod list (Mods > Contagion > Config), built by NeoForge from the config specs.
        // Option names come from the lang files (contagion.configuration.<key>), the tooltips from the config comments.
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
