package com.vortechsinc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.vortechsinc.VortechsInc;
import com.vortechsinc.equipment.WallClimberEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

final class WallClimberRenderer extends EntityRenderer<WallClimberEntity, WallClimberRenderer.State> {
    private final ItemModelResolver models;
    private ItemStack model = ItemStack.EMPTY;

    WallClimberRenderer(EntityRendererProvider.Context context) {
        super(context);
        models = context.getItemModelResolver();
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(WallClimberEntity entity, State state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.yaw = entity.getYRot(partialTick);
        if (model.isEmpty()) model = VortechsInc.WALL_CLIMBER.toStack();
        models.updateForNonLiving(state.cage, model, ItemDisplayContext.FIXED, entity);
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector nodes, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0, 0.5, 0);
        pose.rotateDegrees(Axis.YP, -state.yaw);
        state.cage.submit(pose, nodes, state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor);
        pose.popPose();
        super.submit(state, pose, nodes, camera);
    }

    static final class State extends EntityRenderState {
        private final ItemStackRenderState cage = new ItemStackRenderState();
        private float yaw;
    }
}
