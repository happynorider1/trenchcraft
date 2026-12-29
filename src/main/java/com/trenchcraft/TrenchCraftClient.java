package com.trenchcraft;

import com.trenchcraft.client.FirearmClientController;
import com.trenchcraft.client.FirearmHudOverlay;
import com.trenchcraft.client.FirearmItemRenderer;
import com.trenchcraft.registry.ModItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BuiltinItemRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

public class TrenchCraftClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        FirearmItemRenderer renderer = new FirearmItemRenderer();
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.SMLE_MKIII, renderer);
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.MP18_TRENCH, renderer);
        BuiltinItemRendererRegistry.INSTANCE.register(ModItems.M1911, renderer);

        FirearmClientController.register();
        HudRenderCallback.EVENT.register(new FirearmHudOverlay());
    }
}
