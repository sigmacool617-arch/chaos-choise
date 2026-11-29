package com.narezany.shahed;

import cpw.mods.fml.client.registry.RenderingRegistry;

/** Клиентская часть: рисуем дрон. */
public class ClientProxy extends CommonProxy {

    @Override
    public void registerRenderers() {
        RenderingRegistry.registerEntityRenderingHandler(EntityShahed.class, new RenderShahed());
    }
}
