package net.petemc.contagion;

import net.fabricmc.api.ClientModInitializer;
import me.shedaniel.autoconfig.AutoConfig;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.util.ActionResult;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.petemc.contagion.infection.InfectionHelper;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.network.ContagionNetworkMessages;
import net.petemc.contagion.network.NetworkPayloads;
import org.jetbrains.annotations.NotNull;

public class ContagionClient implements ClientModInitializer, HudRenderCallback {
    private int infectionProtection = -1;

    private int receivedBaseInfectionChance = -1;
    private int receivedMinimumInfectionChance = -1;
    private boolean receivedArmorLowersInfectionChance = false;

    @Override
    public void onInitializeClient() {
        // registered once; before, the callback was added again with every change of the protection value
        HudRenderCallback.EVENT.register(this);
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (receivedBaseInfectionChance != -1 && client.player != null) {
                infectionProtection = getEffectiveInfectProtection(client.player);
            }
        });
        // forget the values of the last server: on a server without Contagion the HUD stays hidden
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> resetHudInfo());
        // the HUD of connected players shows the protection with the old values otherwise (config changed in Mod Menu)
        AutoConfig.getConfigHolder(MainConfig.class).registerSaveListener((holder, config) -> {
            IntegratedServer server = MinecraftClient.getInstance().getServer();
            if (server != null) {
                server.execute(() -> ContagionNetworkMessages.sendHudInfoToAllPlayers(server));
            }
            return ActionResult.PASS;
        });

        ClientPlayNetworking.registerGlobalReceiver(NetworkPayloads.hudDataPayload.ID, (payload, context) -> {
            receivedBaseInfectionChance = payload.baseInfectionChance();
            receivedMinimumInfectionChance = payload.minimumInfectionChance();
            receivedArmorLowersInfectionChance = payload.armorLowersInfectionChance();

            context.client().execute(() -> {
                Contagion.LOGGER.info("Data for client HUD-received: {} {} {}:", receivedBaseInfectionChance, receivedMinimumInfectionChance, receivedArmorLowersInfectionChance);
            });
        });
    }

    private void resetHudInfo() {
        infectionProtection = -1;
        receivedBaseInfectionChance = -1;
        receivedMinimumInfectionChance = -1;
        receivedArmorLowersInfectionChance = false;
    }

    @Override
    public void onHudRender(DrawContext drawContext, RenderTickCounter tickCounter) {
        if (MainConfig.isDisplayCurrentInfectionProtection() && receivedBaseInfectionChance != -1) {
            MinecraftClient mcClient = MinecraftClient.getInstance();
            assert mcClient.player != null;
            if (!mcClient.player.isSpectator()) {
                TextRenderer textRenderer = mcClient.textRenderer;
                MatrixStack matrixStack = drawContext.getMatrices();

                int color = 0xffffff;
                if (infectionProtection == 100) {
                    color = 0xd4af37;
                } else if (infectionProtection >= 75) {
                    color = 0x3fc400;
                } else if (infectionProtection < 30) {
                    color = 0xff5555;
                }

                Identifier texture = Identifier.of("contagion", "textures/hud/contagion_armor16.png");

                drawContext.drawTexture(texture, (drawContext.getScaledWindowWidth() / 2) - 170 + MainConfig.getDeltaX(), drawContext.getScaledWindowHeight() - 19 + MainConfig.getDeltaY(), 0, 0, 16, 16, 16, 16);
                matrixStack.push();
                matrixStack.translate((float) ((drawContext.getScaledWindowWidth() / 2) + 18 - 170 + MainConfig.getDeltaX()), drawContext.getScaledWindowHeight() - 16 + MainConfig.getDeltaY(), 0);
                matrixStack.scale(1, 1, 2.5f);
                drawContext.drawTextWithShadow(textRenderer, infectionProtection + "%", 2, 2, color);
                matrixStack.pop();
            }
        }
    }

    private int getEffectiveInfectProtection(@NotNull ClientPlayerEntity clientPlayerEntity) {
        if (clientPlayerEntity.hasStatusEffect(ContagionEffects.IMMUNITY)) {
            return 100;
        }
        return InfectionHelper.protection(receivedBaseInfectionChance, receivedMinimumInfectionChance,
                receivedArmorLowersInfectionChance, clientPlayerEntity.getArmor());
    }
}
