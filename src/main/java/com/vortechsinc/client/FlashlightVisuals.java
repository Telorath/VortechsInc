package com.vortechsinc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vortechsinc.VortechsInc;
import com.vortechsinc.equipment.FlashlightItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

final class FlashlightVisuals {
    private static final float RANGE = WorldSpotlight.RANGE;
    private static final int SIDES = 12;
    private static final double[] CONE_SECTIONS = {0.0, 0.28, 0.74, 1.0};
    private static final int[] CONE_OPACITY = {0, 12, 16, 0};
    private static final ContextKey<List<RemoteBeam>> REMOTE_BEAMS =
            new ContextKey<>(Identifier.fromNamespaceAndPath(VortechsInc.ID, "remote_flashlights"));
    private record RemoteBeam(Vec3 origin, List<Vec3> rim, BlockHitResult hit) {}

    void extract(ExtractLevelRenderStateEvent event) {
        var local = Minecraft.getInstance().player;
        if (local == null) return;
        var camera = event.getCamera();
        var level = event.getLevel();
        float partialTick = event.getRenderState().worldPartialTicks;
        List<RemoteBeam> remote = new ArrayList<>();
        for (var player : level.players()) {
            if (player == local || player == camera.entity() || player.isInvisibleTo(local)
                    || player.distanceToSqr(camera.position()) > 48 * 48) continue;
            InteractionHand hand = FlashlightItem.emittingHand(player);
            if (hand == null) continue;

            Vec3 eye = player.getEyePosition(partialTick);
            Vec3 direction = player.getViewVector(partialTick);
            Vec3 right = Vec3.directionFromRotation(0, player.getViewYRot(partialTick) + 90);
            Vec3 up = right.cross(direction).normalize();
            boolean mainArm = hand == InteractionHand.MAIN_HAND;
            double side = (player.getMainArm() == HumanoidArm.RIGHT) == mainArm ? 0.23 : -0.23;
            Vec3 origin = eye.add(right.scale(side)).add(0, -0.27, 0).add(direction.scale(0.23));
            if (level.clip(new ClipContext(eye, origin, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType()
                    != HitResult.Type.MISS) origin = eye;

            BlockHitResult hit = level.clip(new ClipContext(origin, origin.add(direction.scale(RANGE)),
                    ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
            double length = Math.sqrt(origin.distanceToSqr(hit.getLocation()));
            if (length < 0.05) continue;
            Vec3 center = origin.add(direction.scale(Math.max(0.03, length - 0.025)));
            double radius = Math.min(4.0, length * 0.28);
            List<Vec3> rim = new ArrayList<>(SIDES);
            for (int i = 0; i < SIDES; i++) {
                double angle = i * Math.TAU / SIDES;
                Vec3 end = center.add(right.scale(radius * Math.cos(angle))).add(up.scale(radius * Math.sin(angle)));
                BlockHitResult edge = level.clip(new ClipContext(origin, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
                if (edge.getType() == HitResult.Type.BLOCK) {
                    end = edge.getLocation().subtract(end.subtract(origin).normalize().scale(0.025));
                }
                rim.add(end);
            }
            remote.add(new RemoteBeam(origin, List.copyOf(rim), hit));
        }
        boolean localBeam = camera.entity() == local && FlashlightItem.emittingHand(local) != null;
        event.getRenderState().setRenderData(WorldSpotlight.ACTIVE, localBeam ? Boolean.TRUE : null);
        event.getRenderState().setRenderData(REMOTE_BEAMS, List.copyOf(remote));
    }

    void submit(SubmitCustomGeometryEvent event) {
        List<RemoteBeam> beams = event.getLevelRenderState().getRenderData(REMOTE_BEAMS);
        if (beams == null) return;
        Vec3 camera = event.getLevelRenderState().cameraRenderState.pos;
        var collector = event.getSubmitNodeCollector();
        for (RemoteBeam beam : beams) {
            var pose = event.getPoseStack();
            // Fade the mesh at both ends. Each spoke still ends at its first collision.
            collector.submitCustomGeometry(pose, RenderTypes.debugQuads(), (matrix, buffer) -> {
                Vec3 origin = beam.origin().subtract(camera);
                for (int i = 0; i < SIDES; i++) {
                    Vec3 edge = beam.rim().get(i).subtract(camera);
                    Vec3 next = beam.rim().get((i + 1) % SIDES).subtract(camera);
                    for (int j = 1; j < CONE_SECTIONS.length; j++) {
                        vertex(matrix, buffer, origin.lerp(edge, CONE_SECTIONS[j - 1]), CONE_OPACITY[j - 1]);
                        vertex(matrix, buffer, origin.lerp(edge, CONE_SECTIONS[j]), CONE_OPACITY[j]);
                        vertex(matrix, buffer, origin.lerp(next, CONE_SECTIONS[j]), CONE_OPACITY[j]);
                        vertex(matrix, buffer, origin.lerp(next, CONE_SECTIONS[j - 1]), CONE_OPACITY[j - 1]);
                    }
                }
            });
            if (beam.hit().getType() == HitResult.Type.BLOCK) {
                collector.submitCustomGeometry(pose, RenderTypes.debugQuads(),
                        (matrix, buffer) -> hitSpot(matrix, buffer, camera, beam.hit()));
            }
        }
    }

    private static void hitSpot(PoseStack.Pose pose, VertexConsumer buffer, Vec3 camera, BlockHitResult hit) {
        Vec3 normal = Vec3.atLowerCornerOf(hit.getDirection().getUnitVec3i());
        Vec3 tangent = Math.abs(normal.y) > 0 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 bitangent = normal.cross(tangent);
        Vec3 center = hit.getLocation().add(normal.scale(0.006));
        Vec3 faceCenter = Vec3.atCenterOf(hit.getBlockPos());
        // Keep the spot inside the struck block's face.
        double radius = Math.min(0.38, 0.499 - Math.max(Math.abs(center.subtract(faceCenter).dot(tangent)),
                Math.abs(center.subtract(faceCenter).dot(bitangent))));
        if (radius <= 0.005) return;
        for (int i = 0; i < SIDES; i++) {
            double first = i * Math.TAU / SIDES;
            double next = (i + 1) * Math.TAU / SIDES;
            vertex(pose, buffer, center.subtract(camera), 115);
            vertex(pose, buffer, center.add(tangent.scale(radius * Math.cos(first)))
                    .add(bitangent.scale(radius * Math.sin(first))).subtract(camera), 0);
            vertex(pose, buffer, center.add(tangent.scale(radius * Math.cos(next)))
                    .add(bitangent.scale(radius * Math.sin(next))).subtract(camera), 0);
            vertex(pose, buffer, center.subtract(camera), 115);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vec3 point, int alpha) {
        buffer.addVertex(pose, (float) point.x, (float) point.y, (float) point.z).setColor(255, 231, 182, alpha);
    }

}
