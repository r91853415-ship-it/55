package dev.sonicexe.client;

import dev.sonicexe.ModEntities;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class SonicExeClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(SonicExeModel.LAYER, SonicExeModel::getTexturedModelData);
        EntityRendererRegistry.register(ModEntities.SONIC_EXE, SonicExeRenderer::new);
    }
}
