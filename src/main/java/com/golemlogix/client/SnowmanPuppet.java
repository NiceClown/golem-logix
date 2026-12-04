package com.golemlogix.client;

import com.golemlogix.client.render.BerBuffers;
import com.golemlogix.client.render.BlockQuads;
import com.golemlogix.client.render.Sprites;
import com.golemlogix.client.render.StandaloneModels;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.Consumer;

/**
 * A snowman "puppet" built from the real snow golem model (two snowballs, a head, stick arms) for renderers: runners in
 * pipes, assemblers on calculators, the foreman with an atlant head. The arms do not stick out sideways as on the golem but reach for
 * given points, for example wrapping a crate in front of the chest.
 * <p>
 * The puppet stands in an "upright" frame: feet at (0, 0, 0), top of the head up (+Y), face forward (+Z); hand and crate points are in
 * model pixels of this frame (the snowman's height without the head is 24, shoulders at height 18).
 */
public final class SnowmanPuppet {
    private static final Identifier TEXTURE = Identifier.withDefaultNamespace("textures/entity/snow_golem/snow_golem.png");
    private static final Quaternionf ROT_X_180 = Axis.XP.rotationDegrees(180f);
    private static final Quaternionf ROT_Y_180 = Axis.YP.rotationDegrees(180f);
    private static final Vector3f SCRATCH_DIR = new Vector3f();
    private static final Quaternionf SCRATCH_QUAT = new Quaternionf();
    /** Shoulders (the left one is +X: facing +Z, the snowman's left arm points to +X). */
    private static final Vector3f LEFT_SHOULDER = new Vector3f(5f, 18f, 0f), RIGHT_SHOULDER = new Vector3f(-5f, 18f, 0f);
    /** The hands wrap a crate in front of the chest: palms on the sides of the crate. */
    public static final Vector3f HOLD_LEFT = new Vector3f(3.2f, 13.5f, 9f), HOLD_RIGHT = new Vector3f(-3.2f, 13.5f, 9f);
    /** Middle of the crate in the hands. */
    public static final Vector3f HOLD_CENTER = new Vector3f(0f, 13.5f, 9.5f);
    /** Arms lowered along the body (a little to the sides). */
    public static final Vector3f REST_LEFT = new Vector3f(9f, 9f, 1.5f), REST_RIGHT = new Vector3f(-9f, 9f, 1.5f);

    public enum Head { SNOW, PUMPKIN, ATLANT }

    /**
     * Pose: bob = hop (pixels), squash = flattening (0 = none, 0.2 = noticeable), headYaw/headPitch in degrees,
     * leftHand/rightHand = where the hands reach.
     */
    public record Pose(float bob, float squash, float headYaw, float headPitch, Vector3f leftHand, Vector3f rightHand) {
        public static Pose holding(float bob) {
            return new Pose(bob, 0f, 0f, 8f, HOLD_LEFT, HOLD_RIGHT);
        }

        public static Pose rest() {
            return new Pose(0f, 0f, 0f, 0f, REST_LEFT, REST_RIGHT);
        }
    }

    private static EntityModelSet bakedFrom;
    private static ModelPart root, headPart, upperPart, lowerPart, leftArmPart, rightArmPart;
    private static int headMeshesEpoch = -1;
    private static BerBuffers.Baked pumpkinMesh;
    private static BerBuffers.Baked atlantHeadMesh;

    private SnowmanPuppet() {
    }

    private static void ensureModel() {
        EntityModelSet current = Minecraft.getInstance().getEntityModels();
        if (root == null || bakedFrom != current) {
            bakedFrom = current;
            root = current.bakeLayer(ModelLayers.SNOW_GOLEM);
            headPart = root.getChild("head");
            upperPart = root.getChild("upper_body");
            lowerPart = root.getChild("lower_body");
            leftArmPart = root.getChild("left_arm");
            rightArmPart = root.getChild("right_arm");
        }
    }

    private static void ensureHeadMeshes() {
        int epoch = Sprites.atlasEpoch();
        if (headMeshesEpoch != epoch || pumpkinMesh == null || atlantHeadMesh == null) {
            headMeshesEpoch = epoch;
            var pumpkinState = Blocks.CARVED_PUMPKIN.defaultBlockState();
            pumpkinMesh = BerBuffers.bake((vc, p) -> BlockQuads.draw(p.last(), vc, pumpkinState, 0, OverlayTexture.NO_OVERLAY));
            atlantHeadMesh = BerBuffers.bake((vc, p) ->
                    StandaloneModels.render(p.last(), vc, AtlantHeadRenderer.HEAD, 1f, 1f, 1f, 0, OverlayTexture.NO_OVERLAY));
        }
    }

    /** Reset the cache on resource reload. */
    public static void invalidate() {
        bakedFrom = null;
        root = null;
        headPart = upperPart = lowerPart = leftArmPart = rightArmPart = null;
        headMeshesEpoch = -1;
        pumpkinMesh = null;
        atlantHeadMesh = null;
    }

    /**
     * Draws the snowman. pos = feet (in the current pose frame), yawDeg = rotation around the vertical (0 = facing +Z of the current
     * pose), scale = model scale (1 = the vanilla snow golem, ~1.75 blocks). held = what is in its hands, drawn in the "upright"
     * frame with the origin at HOLD_CENTER (1 = model pixel / 16).
     */
    public static void render(PoseStack pose, MultiBufferSource buffers, int light, Vector3f pos, float yawDeg, float scale, Head head,
                              Pose p, @Nullable Consumer<PoseStack> held) {
        render(pose, buffers, light, pos, yawDeg, scale, head, p, held, null);
    }

    /**
     * Draws the snowman with an optional {@code onHead} callback invoked in {@code headPart}'s model frame (Y down, face to -Z).
     */
    public static void render(PoseStack pose, MultiBufferSource buffers, int light, Vector3f pos, float yawDeg, float scale, Head head,
                              Pose p, @Nullable Consumer<PoseStack> held, @Nullable Consumer<PoseStack> onHead) {
        ensureModel();
        pose.pushPose();
        pose.translate(pos.x, pos.y, pos.z);
        pose.mulPose(Axis.YP.rotationDegrees(yawDeg));
        pose.scale(scale, scale, scale);
        pose.translate(0f, p.bob() / 16f, 0f);
        if (p.squash() != 0f) {
            pose.scale(1f + p.squash() * 0.5f, 1f - p.squash(), 1f + p.squash() * 0.5f);
        }
        VertexConsumer vc = buffers.getBuffer(RenderTypes.entityCutout(TEXTURE));

        // arms: in the "upright" frame from the shoulder to the hand (the model's stick lies along +X)
        arm(pose, vc, light, leftArmPart, LEFT_SHOULDER, p.leftHand());
        arm(pose, vc, light, rightArmPart, RIGHT_SHOULDER, p.rightHand());

        // body and head: in the model frame (Y down, face to -Z, feet at y = 24); finish all TEXTURE draws before switching buffers
        pose.pushPose();
        pose.mulPose(ROT_X_180);
        pose.translate(0f, -1.5f, 0f);
        headPart.yRot = -p.headYaw() * ((float) Math.PI / 180f);
        headPart.xRot = -p.headPitch() * ((float) Math.PI / 180f);
        upperPart.yRot = headPart.yRot * 0.25f;
        lowerPart.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        upperPart.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        if (head == Head.SNOW) {
            headPart.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        } else {
            pose.pushPose();
            headPart.translateAndRotate(pose);
            pose.translate(0f, -4f / 16f, 0f);
            pose.mulPose(ROT_X_180);
            pose.mulPose(ROT_Y_180);
            if (head == Head.PUMPKIN) {
                ensureHeadMeshes();
                pose.scale(0.625f, 0.625f, 0.625f);
                pose.translate(-0.5f, -0.5f, -0.5f);
                pumpkinMesh.draw(buffers, Sheets.cutoutBlockSheet(), pose.last(), light, 0);
            } else {
                ensureHeadMeshes();
                // the copper atlant head (6x7x6, centred at (8, 9.5, 6)), a little bigger than the snow one, in its place
                pose.scale(1.2f, 1.2f, 1.2f);
                pose.translate(-0.5f, -9.5f / 16f, -6f / 16f);
                atlantHeadMesh.draw(buffers, Sheets.cutoutBlockSheet(), pose.last(), light, 0);
            }
            pose.popPose();
        }
        if (onHead != null) {
            pose.pushPose();
            headPart.translateAndRotate(pose);
            onHead.accept(pose);
            pose.popPose();
        }
        pose.popPose();

        if (held != null) {
            pose.pushPose();
            pose.translate(HOLD_CENTER.x / 16f, HOLD_CENTER.y / 16f, HOLD_CENTER.z / 16f);
            held.accept(pose);
            pose.popPose();
        }
        pose.popPose();
    }

    private static void arm(PoseStack pose, VertexConsumer vc, int light, ModelPart arm, Vector3f shoulder, Vector3f hand) {
        Vector3f d = SCRATCH_DIR.set(hand).sub(shoulder);
        if (d.lengthSquared() < 1e-4f) {
            d.set(1f, 0f, 0f);
        }
        d.normalize();
        pose.pushPose();
        pose.translate(shoulder.x / 16f, shoulder.y / 16f, shoulder.z / 16f);
        pose.mulPose(SCRATCH_QUAT.rotationTo(1f, 0f, 0f, d.x, d.y, d.z));
        arm.x = arm.y = arm.z = 0f;
        arm.xRot = arm.yRot = arm.zRot = 0f;
        arm.render(pose, vc, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
