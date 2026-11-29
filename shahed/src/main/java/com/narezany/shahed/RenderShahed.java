package com.narezany.shahed;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.entity.Entity;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

/** Рисует дрон: поворачивает модель по направлению полёта. */
public class RenderShahed extends Render {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("shahed", "textures/entity/shahed.png");

    private final ModelShahed model = new ModelShahed();

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        if (entity instanceof EntityShahed && ((EntityShahed) entity).isExploding()) {
            return;
        }
        bindEntityTexture(entity);

        GL11.glPushMatrix();
        GL11.glTranslatef((float) x, (float) y + 0.3F, (float) z);
        GL11.glRotatef(180.0F - yaw, 0.0F, 1.0F, 0.0F);
        GL11.glScalef(1.3F, 1.3F, 1.3F);
        model.render(entity, 0.0F, 0.0F, partialTicks, 0.0F, 0.0F, 0.0625F);
        GL11.glPopMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return TEXTURE;
    }
}
