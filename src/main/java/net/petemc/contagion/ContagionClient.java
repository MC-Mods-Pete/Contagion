package net.petemc.contagion;

import me.shedaniel.autoconfig.AutoConfig;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.petemc.contagion.config.MainConfig;
import net.petemc.contagion.effect.ContagionEffects;
import net.petemc.contagion.infection.InfectionHelper;
import net.petemc.contagion.network.ContagionNetworkMessages;
import net.petemc.contagion.network.NetworkPayloads;

public class ContagionClient implements ClientModInitializer {
    Identifier hudArmorTexture = Identifier.fromNamespaceAndPath(Contagion.MOD_ID, "textures/hud/contagion_transparent16.png");
    Identifier contagionHudElement = Identifier.fromNamespaceAndPath(Contagion.MOD_ID, "infection_protection_hud");

    private int hudTextColor;

    private int infectionProtection = -1;

    private int receivedBaseInfectionChance = -1;
    private int receivedMinimumInfectionChance = -1;
    private boolean receivedArmorLowersInfectionChance = false;

    @Override
    public void onInitializeClient() {
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            if (receivedBaseInfectionChance == -1) {
                // no values from the server (yet), e.g. on a server without Contagion: hide the HUD
                hudArmorTexture = Identifier.fromNamespaceAndPath(Contagion.MOD_ID, "textures/hud/contagion_transparent16.png");
                hudTextColor = 0x0;
            } else {
                if (client.player != null) {
                    infectionProtection = getEffectiveInfectProtection(client.player);
                    if (!client.player.isSpectator() && MainConfig.isDisplayCurrentInfectionProtection()) {
                        hudArmorTexture = Identifier.fromNamespaceAndPath(Contagion.MOD_ID, "textures/hud/contagion_armor16.png");
                        if (infectionProtection == 100) {
                            hudTextColor = 0xffd4af37;
                        } else if (infectionProtection >= 75) {
                            hudTextColor = 0xff3fc400;
                        } else if (infectionProtection < 30) {
                            hudTextColor = 0xffff5555;
                        } else {
                            hudTextColor = 0xffffffff;
                        }
                    } else {
                        hudArmorTexture = Identifier.fromNamespaceAndPath(Contagion.MOD_ID, "textures/hud/contagion_transparent16.png");
                        hudTextColor = 0x0;
                    }
                }
            }
        });

        // forget the values of the last server: on a server without Contagion the HUD stays hidden
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> resetHudInfo());
        // the HUD of connected players shows the protection with the old values otherwise (config changed in Mod Menu)
        AutoConfig.getConfigHolder(MainConfig.class).registerSaveListener((holder, config) -> {
            IntegratedServer server = Minecraft.getInstance().getSingleplayerServer();
            if (server != null) {
                server.execute(() -> ContagionNetworkMessages.sendHudInfoToAllPlayers(server));
            }
            return InteractionResult.PASS;
        });

        HudElementRegistry.addLast(contagionHudElement, (context, tCounter) -> {
            context.blit(RenderPipelines.GUI_TEXTURED, hudArmorTexture, (context.guiWidth() / 2) - 170 + MainConfig.getDeltaX(), context.guiHeight() - 19 + MainConfig.getDeltaY(), 0f, 0f, 16, 16, 16, 16);
            context.text(Minecraft.getInstance().font, infectionProtection + "%", (context.guiWidth() / 2) + 18 - 170 + MainConfig.getDeltaX(), context.guiHeight() - 14 + MainConfig.getDeltaY(), hudTextColor, true);
        });

        ClientPlayNetworking.registerGlobalReceiver(NetworkPayloads.hudDataPayload.TYPE, (payload, context) -> {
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

    private int getEffectiveInfectProtection(LocalPlayer clientPlayerEntity) {
        if (clientPlayerEntity.hasEffect(ContagionEffects.IMMUNITY)) {
            return 100;
        }
        return InfectionHelper.protection(receivedBaseInfectionChance, receivedMinimumInfectionChance,
                receivedArmorLowersInfectionChance, clientPlayerEntity.getArmorValue());
    }
}
