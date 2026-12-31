package com.xyrth.distantbirds.client;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

public class BirdLayerRenderer extends Render {

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        ((BirdLayer) entity).drawer.drawCloseBirds(partialTicks);
    }

    /** Each bird binds its own texture. */
    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }
}
