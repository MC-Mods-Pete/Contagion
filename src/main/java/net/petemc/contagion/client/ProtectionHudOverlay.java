package net.petemc.contagion.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.gui.overlay.IGuiOverlay;
import net.petemc.contagion.config.MainConfig;

public class ProtectionHudOverlay {
    private static final ResourceLocation texture = new ResourceLocation("contagion", "textures/hud/contagion_armor16.png");

    public static int infectionProtection = -1;
    public static int cachedInfectionProtection = -1;

    public static int receivedBaseInfectionChance = -1;
    public static int receivedMinimumInfectionChance = -1;
    public static boolean receivedArmorLowersInfectionChance = false;

    /** Forget the values of the last server: on a server without Contagion the HUD stays hidden. */
    public static void reset() {
        infectionProtection = -1;
        cachedInfectionProtection = -1;
        receivedBaseInfectionChance = -1;
        receivedMinimumInfectionChance = -1;
        receivedArmorLowersInfectionChance = false;
    }

    public static final IGuiOverlay HUD_PROTECTION = ((gui, poseStack, partialTick, width, height) -> {
        Minecraft mc = Minecraft.getInstance();

        int color = 0xffffff;
        if (infectionProtection == 100) {
            color = 0xd4af37;
        } else if (infectionProtection >= 75) {
            color = 0x3fc400;
        } else if (infectionProtection < 30) {
            color = 0xff5555;
        }

        if ((MainConfig.isDisplayCurrentInfectionProtection()) && (receivedBaseInfectionChance != -1)) {
            assert mc.gameMode != null;
            if (mc.gameMode.hasExperience() || mc.gameMode.hasInfiniteItems()) {
                RenderSystem.setShader(GameRenderer::getPositionTexShader);
                RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
                RenderSystem.setShaderTexture(0, texture);
                GuiComponent.blit(poseStack, (width / 2) - 170 + MainConfig.getDeltaX(), height - 19 + MainConfig.getDeltaY(), 0, 0, 16, 16, 16, 16);
                GuiComponent.drawString(poseStack, mc.font, infectionProtection + "%", (width / 2) + 18 - 170 + MainConfig.getDeltaX(), height - 14 + MainConfig.getDeltaY(), color);
            }
        }
    });
}
