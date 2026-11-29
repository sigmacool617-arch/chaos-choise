package com.narezany.shahed;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;

/**
 * Простая 3D-модель дрона: корпус, нос, мотор, крылья, хвост и винт.
 * Текстура 32x32.
 */
public class ModelShahed extends ModelBase {

    private final ModelRenderer body;
    private final ModelRenderer nose;
    private final ModelRenderer engine;
    private final ModelRenderer wingLeft;
    private final ModelRenderer wingRight;
    private final ModelRenderer tail;
    private final ModelRenderer rotor;

    public ModelShahed() {
        textureWidth = 32;
        textureHeight = 32;

        body = new ModelRenderer(this, 0, 0);
        body.addBox(-2.0F, -2.0F, -5.0F, 4, 4, 10);
        body.setRotationPoint(0.0F, 0.0F, 0.0F);

        nose = new ModelRenderer(this, 0, 16);
        nose.addBox(-1.5F, -1.5F, -3.0F, 3, 3, 3);
        nose.setRotationPoint(0.0F, 0.0F, -5.0F);

        engine = new ModelRenderer(this, 0, 22);
        engine.addBox(-1.0F, -2.0F, -1.0F, 2, 2, 2);
        engine.setRotationPoint(0.0F, -2.0F, 2.0F);

        wingLeft = new ModelRenderer(this, 10, 16);
        wingLeft.addBox(0.0F, 0.0F, -2.0F, 8, 1, 4);
        wingLeft.setRotationPoint(2.0F, 0.0F, 0.0F);

        wingRight = new ModelRenderer(this, 10, 16);
        wingRight.mirror = true;
        wingRight.addBox(-8.0F, 0.0F, -2.0F, 8, 1, 4);
        wingRight.setRotationPoint(-2.0F, 0.0F, 0.0F);

        tail = new ModelRenderer(this, 18, 22);
        tail.addBox(-0.5F, 0.0F, 0.0F, 1, 3, 3);
        tail.setRotationPoint(0.0F, -1.0F, 5.0F);

        rotor = new ModelRenderer(this, 12, 28);
        rotor.addBox(-4.0F, -0.5F, -0.5F, 8, 1, 1);
        rotor.setRotationPoint(0.0F, -4.0F, 2.0F);
    }

    @Override
    public void render(Entity entity, float f, float f1, float f2, float f3, float f4, float f5) {
        body.render(f5);
        nose.render(f5);
        engine.render(f5);
        wingLeft.render(f5);
        wingRight.render(f5);
        tail.render(f5);

        // винт крутится
        rotor.rotateAngleY = (entity.ticksExisted + f2) * 0.9F;
        rotor.render(f5);
    }
}
