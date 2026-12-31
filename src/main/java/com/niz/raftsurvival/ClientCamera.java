package com.niz.raftsurvival;

import java.util.List;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

public class ClientCamera {
    private static final KeyMapping FAR = key("far", GLFW.GLFW_KEY_O);
    private static final KeyMapping NEAR = key("near", GLFW.GLFW_KEY_U);
    private static final KeyMapping ANCHOR = key("anchor", GLFW.GLFW_KEY_R);
    private static final KeyMapping WAVES = key("waves", GLFW.GLFW_KEY_K);
    private static float extra = 0;

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.raftsurvival." + name, InputConstants.Type.KEYSYM, code, "key.categories.raftsurvival");
    }

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(FAR);
            e.register(NEAR);
            e.register(ANCHOR);
            e.register(WAVES);
        });
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(RaftSurvival.SHIP.get(), ShipRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(RaftSurvival.FLOTSAM.get(), FlotsamRenderer::new));
        NeoForge.EVENT_BUS.addListener(ShipClicks::onUse);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(RaftSurvival.HOOK_ENTITY.get(), HookRenderer::new));
        NeoForge.EVENT_BUS.addListener(WaveRenderer::render);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(RaftSurvival.SHARK.get(), SharkRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) ->
                e.registerLayerDefinition(SharkModel.LAYER, SharkModel::create));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(RaftSurvival.ANCHOR_ENTITY.get(), context -> new AnchorRenderer()));
        // clearer water: see twice as far under the surface
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ViewportEvent.RenderFog e) -> {
            if (e.getType() != net.minecraft.world.level.material.FogType.WATER) return;
            e.scaleFarPlaneDistance(2.0F);
            e.setCanceled(true);
        });
        // the deeper you go, the darker the water
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ViewportEvent.ComputeFogColor e) -> {
            if (e.getCamera().getFluidInCamera() != net.minecraft.world.level.material.FogType.WATER) return;
            float light = net.minecraft.util.Mth.clamp(1 - (float) (Ships.WATER_LINE - e.getCamera().getPosition().y) / 80, 0.15F, 1);
            e.setRed(e.getRed() * light);
            e.setGreen(e.getGreen() * light);
            e.setBlue(e.getBlue() * light);
        });
        modBus.addListener((RegisterMenuScreensEvent e) -> {
            e.register(RaftSurvival.HELM.get(), HelmScreen::new);
            e.register(RaftSurvival.ENGINE_MENU.get(), EngineScreen::new);
        });
        modBus.addListener((ModelEvent.RegisterAdditional e) -> {
            e.register(ShipRenderer.BASE);
            e.register(ShipRenderer.SPIN);
            List.of(ShipRenderer.RUDDER, ShipRenderer.WINCH, ShipRenderer.DRUM, ShipRenderer.CRANK,
                    ShipRenderer.PUMP, ShipRenderer.HANDLE).forEach(e::register);
            ShipRenderer.HUBS.forEach(e::register);
            ShipRenderer.BLADES.forEach(e::register);
        });
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "ship_hud"), ShipHud::render));
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAbove(VanillaGuiLayers.FOOD_LEVEL,
                ResourceLocation.fromNamespaceAndPath(RaftSurvival.MODID, "thirst"), ThirstHud::render));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            WaveRenderer.spray();
            while (WAVES.consumeClick()) WaveRenderer.on = !WaveRenderer.on;
            while (ANCHOR.consumeClick()) PacketDistributor.sendToServer(new AnchorPayload());
            while (FAR.consumeClick()) extra = Math.min(extra + 2, 28);
            while (NEAR.consumeClick()) extra = Math.max(extra - 2, 0);
        });
        // third person view (F5) only
        NeoForge.EVENT_BUS.addListener((CalculateDetachedCameraDistanceEvent e) -> e.setDistance(e.getDistance() + extra));
    }
}
