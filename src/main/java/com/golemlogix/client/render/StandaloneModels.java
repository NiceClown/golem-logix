package com.golemlogix.client.render;

import com.golemlogix.GolemLogixMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Models the renderers draw by hand (turbines, fins, the atlant head, pipe plugs, docks and heat lamps): baked as standalone quad collections and
 * drawn quad by quad into a buffer.
 */
@EventBusSubscriber(modid = GolemLogixMod.MOD_ID, value = Dist.CLIENT)
public final class StandaloneModels {
    private static final Map<Identifier, StandaloneModelKey<QuadCollection>> KEYS = new LinkedHashMap<>();
    private static final QuadInstance INSTANCE = new QuadInstance();
    private static final Vector3f SCRATCH_NORMAL = new Vector3f();

    public static final Identifier FIN = add("block/cooling_coprocessor_fin");
    public static final Identifier DIODE_WHEEL = add("block/cryo_diode_wheel");
    public static final Identifier TURBINE = add("block/golem_interface_turbine");
    public static final Identifier PENDULUM = add("block/golem_interface_pendulum");
    public static final Identifier ATLANT_HEAD = add("block/atlas_atlant_head");
    public static final Identifier PLUG_BASIC = add("block/basic_snow_pipe_plug");
    public static final Identifier PLUG_DENSE = add("block/dense_frost_pipe_plug");
    public static final Identifier DOCK_BASIC = add("block/basic_snow_pipe_dock");
    public static final Identifier DOCK_DENSE = add("block/dense_frost_pipe_dock");
    public static final Identifier LAMP_BASIC = add("block/basic_snow_pipe_lamp");
    public static final Identifier LAMP_DENSE = add("block/dense_frost_pipe_lamp");
    public static final Identifier LAMP_BASIC_WIDE = add("block/basic_snow_pipe_lamp_wide");
    public static final Identifier LAMP_DENSE_WIDE = add("block/dense_frost_pipe_lamp_wide");

    private StandaloneModels() {
    }

    private static Identifier add(String path) {
        Identifier id = Identifier.fromNamespaceAndPath(GolemLogixMod.MOD_ID, path);
        KEYS.put(id, new StandaloneModelKey<>(id::toString));
        return id;
    }

    @SubscribeEvent
    public static void register(ModelEvent.RegisterStandalone event) {
        KEYS.forEach((id, key) -> event.register(key, SimpleUnbakedStandaloneModel.quadCollection(id)));
    }

    public static List<BakedQuad> quads(Identifier model) {
        StandaloneModelKey<QuadCollection> key = KEYS.get(model);
        QuadCollection q = key == null ? null : Minecraft.getInstance().getModelManager().getStandaloneModel(key);
        return q == null ? List.of() : q.getAll();
    }

    /** All the model's quads into the buffer, tinted, at the given light (was ModelBlockRenderer#renderModel). */
    public static void render(PoseStack.Pose pose, VertexConsumer buffer, Identifier model, float r, float g, float b, int light, int overlay) {
        render(pose, buffer, quads(model), r, g, b, light, overlay);
    }

    /** Pre-fetched quads into the buffer, tinted, at the given light (avoids repeated model lookups inside loops). */
    public static void render(PoseStack.Pose pose, VertexConsumer buffer, List<BakedQuad> quads, float r, float g, float b, int light, int overlay) {
        INSTANCE.setColor(ARGB.colorFromFloat(1f, r, g, b));
        INSTANCE.setLightCoords(light);
        INSTANCE.setOverlayCoords(overlay);
        for (BakedQuad quad : quads) {
            buffer.putBakedQuad(pose, quad, INSTANCE);
        }
    }

    /**
     * Renders a standalone model's quads with vanilla directional face shading ({@code UP=1.0}, {@code NORTH/SOUTH=0.8},
     * {@code EAST/WEST=0.6}, {@code DOWN=0.5}) computed from each quad's pose-transformed normal, split by emission pass.
     * Required when baking models onto {@code DefaultVertexFormat.BLOCK} buffers where dynamic GPU normal lighting is inactive.
     *
     * @param emissiveOnly {@code true} to emit only {@code lightEmission > 0} quads (unshaded); {@code false} for lit quads.
     */
    public static void renderShaded(PoseStack.Pose pose, VertexConsumer buffer, Identifier model,
                                    float r, float g, float b, int light, int overlay, boolean emissiveOnly) {
        renderShaded(pose, buffer, quads(model), r, g, b, light, overlay, emissiveOnly);
    }

    /** Pre-fetched quads variant of {@link #renderShaded(PoseStack.Pose, VertexConsumer, Identifier, float, float, float, int, int, boolean)}. */
    public static void renderShaded(PoseStack.Pose pose, VertexConsumer buffer, List<BakedQuad> quads,
                                    float r, float g, float b, int light, int overlay, boolean emissiveOnly) {
        INSTANCE.setLightCoords(light);
        INSTANCE.setOverlayCoords(overlay);
        for (BakedQuad quad : quads) {
            boolean emissive = quad.materialInfo().lightEmission() > 0;
            if (emissive != emissiveOnly) {
                continue;
            }
            float shade = (!emissive && quad.materialInfo().shade()) ? faceShade(pose, quad) : 1f;
            INSTANCE.setColor(ARGB.colorFromFloat(1f, r * shade, g * shade, b * shade));
            buffer.putBakedQuad(pose, quad, INSTANCE);
        }
    }

    /** Computes vanilla directional block-face shade from a quad's world-transformed geometric normal (supports rotated chamfers). */
    private static float faceShade(PoseStack.Pose pose, BakedQuad quad) {
        Vector3fc p0 = quad.position0();
        Vector3fc p1 = quad.position1();
        Vector3fc p2 = quad.position2();
        Vector3fc p3 = quad.position3();
        float ax = p2.x() - p0.x(), ay = p2.y() - p0.y(), az = p2.z() - p0.z();
        float bx = p3.x() - p1.x(), by = p3.y() - p1.y(), bz = p3.z() - p1.z();
        float nx = ay * bz - az * by;
        float ny = az * bx - ax * bz;
        float nz = ax * by - ay * bx;
        Vector3fc dir = quad.direction().getUnitVec3f();
        float lenSq = nx * nx + ny * ny + nz * nz;
        if (lenSq < 1e-10f) {
            nx = dir.x();
            ny = dir.y();
            nz = dir.z();
        } else if (nx * dir.x() + ny * dir.y() + nz * dir.z() < 0f) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }
        SCRATCH_NORMAL.set(nx, ny, nz);
        pose.transformNormal(SCRATCH_NORMAL, SCRATCH_NORMAL);
        float tLenSq = SCRATCH_NORMAL.lengthSquared();
        if (tLenSq > 1e-10f) {
            SCRATCH_NORMAL.mul(org.joml.Math.invsqrt(tLenSq));
        }
        float tx = SCRATCH_NORMAL.x, ty = SCRATCH_NORMAL.y, tz = SCRATCH_NORMAL.z;
        float shadeY = ty >= 0f ? 1.0f : 0.5f;
        return tx * tx * 0.6f + ty * ty * shadeY + tz * tz * 0.8f;
    }
}
