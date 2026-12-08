package com.golemlogix.client;

import com.golemlogix.blocks.CryoVoidValveBlock;
import com.golemlogix.blocks.PatternProviderBlock;
import com.golemlogix.blocks.ProviderOutput;
import com.golemlogix.client.ghost.GolemKeys;
import com.golemlogix.network.CaliperRotatePayload;
import com.golemlogix.system.CaliperRotations;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Clean-room Golem Logix "Vernier Gimbal Dial": walnut, aged brass, copper, and cryo-cyan radial
 * selector opened while holding the Brass Setting Caliper and pressing {@link GolemKeys#CALIPER_ROTATE} (default R).
 * Keeps the live 3D world unblurred behind the dial and renders a live 3D isometric preview of the
 * selected {@link BlockState} inside the central brass lens.
 */
public final class CaliperRotateScreen extends Screen {
    private static final int OUTER_RADIUS = 82;
    private static final int INNER_RADIUS = 34;
    private static final int NODE_RADIUS = 58;
    private static final double DEADZONE_PX = 24.0;
    private static final float PREVIEW_PITCH_DEG = 28.0f;
    private static final Direction[] SIDES = {
            null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    private final BlockPos targetPos;
    private final List<CaliperRotations.RotationCandidate> candidates;
    private final Block targetBlock;
    private final Component blockName;
    private final ItemStack fallbackIcon;
    private final boolean[] hasBakedModel;
    private final String[] shortBadges;

    private int currentIndex;
    private int selectedIndex;
    private boolean wheelSelection;
    private boolean committedOrCancelled;
    private boolean sawKeyHeld;
    private double lastMouseX = Double.NaN;
    private double lastMouseY = Double.NaN;
    private float previewYawDeg;

    public CaliperRotateScreen(BlockPos targetPos, List<CaliperRotations.RotationCandidate> candidates) {
        super(Component.translatable("gui.golem_logix.caliper.rotate.title"));
        this.targetPos = targetPos.immutable();
        this.candidates = List.copyOf(candidates);

        Minecraft mc = Minecraft.getInstance();
        BlockState worldState = mc.level != null ? mc.level.getBlockState(targetPos) : candidates.get(0).state();
        this.targetBlock = worldState.getBlock();
        this.blockName = targetBlock.getName();
        this.fallbackIcon = new ItemStack(targetBlock);
        this.currentIndex = CaliperRotations.currentIndex(worldState, this.candidates);
        this.selectedIndex = this.currentIndex >= 0 ? this.currentIndex : 0;

        this.hasBakedModel = new boolean[this.candidates.size()];
        this.shortBadges = new String[this.candidates.size()];
        for (int i = 0; i < this.candidates.size(); i++) {
            BlockState st = this.candidates.get(i).state();
            this.hasBakedModel[i] = hasBakedQuads(st);
            this.shortBadges[i] = shortBadgeFor(this.candidates.get(i));
        }

        float playerYaw = mc.player != null ? mc.player.getYRot() : 180.0f;
        this.previewYawDeg = Mth.wrapDegrees(playerYaw + 180.0f + 22.0f);
        this.sawKeyHeld = isRotateKeyDown(mc);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (committedOrCancelled) {
            return;
        }
        Minecraft mc = this.minecraft;
        if (mc == null || mc.level == null || mc.player == null) {
            cancelAndClose();
            return;
        }
        if (!CaliperRotations.isHoldingCaliper(mc.player)
                || !mc.player.canInteractWithBlock(targetPos, 1.0)
                || !mc.level.isLoaded(targetPos)) {
            cancelAndClose();
            return;
        }
        BlockState live = mc.level.getBlockState(targetPos);
        if (live.getBlock() != targetBlock) {
            cancelAndClose();
            return;
        }
        currentIndex = CaliperRotations.currentIndex(live, candidates);
        previewYawDeg = Mth.wrapDegrees(mc.player.getYRot() + 180.0f + 22.0f);

        boolean keyDown = isRotateKeyDown(mc);
        if (keyDown) {
            sawKeyHeld = true;
        } else if (sawKeyHeld) {
            commitAndClose();
        }
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        // Intentionally NO fullscreen blur or dark overlay: keep the live 3D block behind the dial bright and sharp.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        updateHoverFromMouse(mouseX, mouseY);
        int cx = width / 2;
        int cy = height / 2;
        int count = candidates.size();

        // Subtle local halo strictly behind the brass dial
        drawDisc(g, cx, cy, OUTER_RADIUS + 14, 0x260E0906);
        drawDisc(g, cx, cy, OUTER_RADIUS + 7, 0x380E0906);

        // 1. Walnut-and-brass Vernier Gimbal outer housing & recessed instrument ring
        drawDialHousing(g, cx, cy, count);

        // 2. Selected sector vernier pointer needle from central hub
        if (selectedIndex >= 0 && selectedIndex < count) {
            double selAngle = sectorAngleRad(selectedIndex, count);
            drawVernierNeedle(g, cx, cy, selAngle, selectedIndex != currentIndex);
        }

        // 3. Radial sector badges around the ring
        for (int i = 0; i < count; i++) {
            double angle = sectorAngleRad(i, count);
            int nx = cx + (int) Math.round(Math.sin(angle) * NODE_RADIUS);
            int ny = cy - (int) Math.round(Math.cos(angle) * NODE_RADIUS);
            boolean isCurrent = (i == currentIndex);
            boolean isSelected = (i == selectedIndex);
            boolean isMounted = isMountedValve(candidates.get(i).state());
            drawSectorNode(g, nx, ny, shortBadges[i], isCurrent, isSelected, isMounted);
        }

        // 4. Central brass vernier lens & live 3D rotating BlockState preview
        drawCentralLens(g, cx, cy);

        // 5. Top orientation readout plaque & bottom control hint pill
        drawTopPlaque(g, cx, cy);
        drawBottomHint(g, cx, cy);
    }

    private void drawDialHousing(GuiGraphics g, int cx, int cy, int count) {
        // Concentric walnut & aged brass rings
        drawDisc(g, cx, cy, OUTER_RADIUS + 3, GolemGui.WOOD_DARK);
        drawDisc(g, cx, cy, OUTER_RADIUS + 2, GolemGui.BRASS_DARK);
        drawDisc(g, cx, cy, OUTER_RADIUS + 1, GolemGui.BRASS);
        drawDisc(g, cx, cy, OUTER_RADIUS - 1, GolemGui.WOOD_DARK);
        drawDisc(g, cx, cy, OUTER_RADIUS - 2, 0xE8241911);
        drawDisc(g, cx, cy, OUTER_RADIUS - 6, 0xD82E2016);

        // Fine vernier degree tick marks around the brass bezel (every 10 degrees; major every 30 degrees)
        for (int deg = 0; deg < 360; deg += 10) {
            double rad = Math.toRadians(deg);
            boolean major = (deg % 30 == 0);
            boolean cardinal = (deg % 90 == 0);
            int rOuter = OUTER_RADIUS - 1;
            int rInner = cardinal ? OUTER_RADIUS - 7 : (major ? OUTER_RADIUS - 5 : OUTER_RADIUS - 3);
            int color = cardinal ? GolemGui.BRASS_L : (major ? GolemGui.BRASS : GolemGui.COPPER);
            drawRadialLine(g, cx, cy, rad, rInner, rOuter, color);
        }

        // Subtle radial sector boundary hairlines inside the walnut track
        if (count >= 2) {
            double step = (Math.PI * 2.0) / count;
            for (int i = 0; i < count; i++) {
                double boundary = (i + 0.5) * step;
                drawRadialLine(g, cx, cy, boundary, INNER_RADIUS + 3, OUTER_RADIUS - 6, 0x804A3322);
            }
        }

        // 8 decorative copper rivets around the outer brass rim
        for (int i = 0; i < 8; i++) {
            double rad = Math.toRadians(i * 45 + 22.5);
            int rx = cx + (int) Math.round(Math.sin(rad) * (OUTER_RADIUS - 2));
            int ry = cy - (int) Math.round(Math.cos(rad) * (OUTER_RADIUS - 2));
            g.fill(rx - 1, ry - 1, rx + 2, ry + 2, GolemGui.WOOD_DARK);
            g.fill(rx - 1, ry - 1, rx + 1, ry + 1, GolemGui.COPPER);
            g.fill(rx - 1, ry - 1, rx, ry, GolemGui.BRASS_L);
        }
    }

    private void drawVernierNeedle(GuiGraphics g, int cx, int cy, double angle, boolean activeChange) {
        int outerGlow = activeChange ? GolemGui.CYAN : GolemGui.BRASS;
        int coreColor = activeChange ? GolemGui.CYAN_CORE : GolemGui.BRASS_L;
        double sx = Math.sin(angle);
        double cyDir = -Math.cos(angle);
        double px = -cyDir;
        double py = sx;

        // Tapered pointer shaft from inner hub rim toward the selected node
        int rStart = INNER_RADIUS + 2;
        int rEnd = NODE_RADIUS - 14;
        for (int r = rStart; r <= rEnd; r++) {
            double bx = cx + sx * r;
            double by = cy + cyDir * r;
            int ix = (int) Math.round(bx);
            int iy = (int) Math.round(by);
            if (r < rStart + 6) {
                g.fill((int) Math.round(bx + px), (int) Math.round(by + py),
                        (int) Math.round(bx + px) + 1, (int) Math.round(by + py) + 1, GolemGui.BRASS_DARK);
                g.fill((int) Math.round(bx - px), (int) Math.round(by - py),
                        (int) Math.round(bx - px) + 1, (int) Math.round(by - py) + 1, GolemGui.BRASS_DARK);
            }
            g.fill(ix - 1, iy - 1, ix + 2, iy + 2, outerGlow);
            g.fill(ix, iy, ix + 1, iy + 1, coreColor);
        }

        // Luminous rim indicator notch on the outer brass bezel at the selected angle
        int tx = cx + (int) Math.round(sx * (OUTER_RADIUS + 1));
        int ty = cy + (int) Math.round(cyDir * (OUTER_RADIUS + 1));
        g.fill(tx - 2, ty - 2, tx + 3, ty + 3, GolemGui.WOOD_DARK);
        g.fill(tx - 1, ty - 1, tx + 2, ty + 2, coreColor);
    }

    private void drawSectorNode(GuiGraphics g, int nx, int ny, String badge,
                                boolean isCurrent, boolean isSelected, boolean isMounted) {
        int w = Math.max(24, font.width(badge) + 10);
        int h = 16;
        int x0 = nx - w / 2;
        int y0 = ny - h / 2;
        int x1 = x0 + w;
        int y1 = y0 + h;

        int outerBorder;
        int innerBorder;
        int fill;
        int textColor;
        if (isSelected) {
            outerBorder = GolemGui.CYAN;
            innerBorder = GolemGui.CYAN_CORE;
            fill = 0xF0152B31;
            textColor = GolemGui.CYAN_CORE;
        } else if (isCurrent) {
            outerBorder = GolemGui.BRASS_L;
            innerBorder = GolemGui.BRASS;
            fill = 0xEB352315;
            textColor = GolemGui.BRASS_L;
        } else {
            outerBorder = GolemGui.BRASS_DARK;
            innerBorder = GolemGui.WOOD_LIGHT;
            fill = 0xE021160F;
            textColor = GolemGui.PARCHMENT;
        }

        g.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, GolemGui.WOOD_DARK);
        g.fill(x0, y0, x1, y1, outerBorder);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, innerBorder);
        g.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, fill);

        // Bright cyan corner ticks on the hovered/selected node
        if (isSelected) {
            g.fill(x0, y0, x0 + 3, y0 + 1, GolemGui.CYAN_CORE);
            g.fill(x0, y0, x0 + 1, y0 + 3, GolemGui.CYAN_CORE);
            g.fill(x1 - 3, y0, x1, y0 + 1, GolemGui.CYAN_CORE);
            g.fill(x1 - 1, y0, x1, y0 + 3, GolemGui.CYAN_CORE);
            g.fill(x0, y1 - 1, x0 + 3, y1, GolemGui.CYAN_CORE);
            g.fill(x0, y1 - 3, x0 + 1, y1, GolemGui.CYAN_CORE);
            g.fill(x1 - 3, y1 - 1, x1, y1, GolemGui.CYAN_CORE);
            g.fill(x1 - 1, y1 - 3, x1, y1, GolemGui.CYAN_CORE);
        }

        int tw = font.width(badge);
        g.drawString(font, badge, nx - tw / 2, ny - 4, textColor, true);

        // Warm brass/amber indicator pip for the block's current in-world orientation
        if (isCurrent) {
            g.fill(x1 - 5, y0 - 2, x1 - 1, y0 + 2, GolemGui.WOOD_DARK);
            g.fill(x1 - 4, y0 - 1, x1 - 2, y0 + 1, GolemGui.BRASS_L);
        }
        // Subtle cyan mount pip when a Cryo-Void Valve direction snaps onto an adjacent Copper Drive Bay
        if (isMounted) {
            g.fill(x0 + 1, y0 - 2, x0 + 5, y0 + 2, GolemGui.WOOD_DARK);
            g.fill(x0 + 2, y0 - 1, x0 + 4, y0 + 1, GolemGui.CYAN);
        }
    }

    private void drawCentralLens(GuiGraphics g, int cx, int cy) {
        // Double brass hub bezel around the sunken vernier glass aperture
        drawDisc(g, cx, cy, INNER_RADIUS + 2, GolemGui.WOOD_DARK);
        drawDisc(g, cx, cy, INNER_RADIUS + 1, GolemGui.BRASS_DARK);
        drawDisc(g, cx, cy, INNER_RADIUS, GolemGui.BRASS);
        drawDisc(g, cx, cy, INNER_RADIUS - 2, GolemGui.BRASS_L);
        drawDisc(g, cx, cy, INNER_RADIUS - 3, GolemGui.WOOD_DARK);
        drawDisc(g, cx, cy, INNER_RADIUS - 4, 0xEE10171B);

        // Subtle glowing vernier crosshairs inside the aperture
        g.fill(cx - INNER_RADIUS + 6, cy, cx - INNER_RADIUS + 11, cy + 1, GolemGui.CYAN_DARK);
        g.fill(cx + INNER_RADIUS - 11, cy, cx + INNER_RADIUS - 6, cy + 1, GolemGui.CYAN_DARK);
        g.fill(cx, cy - INNER_RADIUS + 6, cx + 1, cy - INNER_RADIUS + 11, GolemGui.CYAN_DARK);
        g.fill(cx, cy + INNER_RADIUS - 11, cx + 1, cy + INNER_RADIUS - 6, GolemGui.CYAN_DARK);

        if (selectedIndex < 0 || selectedIndex >= candidates.size()) {
            return;
        }
        BlockState previewState = candidates.get(selectedIndex).state();
        if (hasBakedModel[selectedIndex] && previewState.getRenderShape() == RenderShape.MODEL) {
            g.flush();
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(cx, cy, 150.0f);
            pose.mulPose(new Matrix4f().scaling(1.0f, -1.0f, 1.0f));
            pose.scale(27.0f, 27.0f, 27.0f);
            pose.mulPose(Axis.XP.rotationDegrees(PREVIEW_PITCH_DEG));
            pose.mulPose(Axis.YP.rotationDegrees(previewYawDeg));
            pose.translate(-0.5f, -0.5f, -0.5f);

            Lighting.setupFor3DItems();
            RenderSystem.enableDepthTest();
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                    previewState, pose, g.bufferSource(),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY, null);
            g.flush();
            Lighting.setupForFlatItems();
            pose.popPose();
        } else if (!fallbackIcon.isEmpty()) {
            PoseStack pose = g.pose();
            pose.pushPose();
            pose.translate(cx - 16.0f, cy - 16.0f, 100.0f);
            pose.scale(2.0f, 2.0f, 1.0f);
            g.renderItem(fallbackIcon, 0, 0);
            pose.popPose();
        }
    }

    private void drawTopPlaque(GuiGraphics g, int cx, int cy) {
        Component currentLabel = (currentIndex >= 0 && currentIndex < candidates.size())
                ? candidates.get(currentIndex).label()
                : Component.literal("-");
        CaliperRotations.RotationCandidate selected = candidates.get(selectedIndex);
        Component selectedLabel = selected.label();

        String arrowText;
        boolean changed = selectedIndex != currentIndex;
        if (changed) {
            arrowText = currentLabel.getString() + "  ->  " + selectedLabel.getString();
        } else {
            arrowText = selectedLabel.getString() + " (" + Component.translatable("gui.golem_logix.caliper.rotate.current").getString() + ")";
        }
        if (isMountedValve(selected.state())) {
            arrowText += "  [" + Component.translatable("gui.golem_logix.caliper.rotate.mounted").getString() + "]";
        }

        int contentW = Math.max(font.width(blockName), font.width(arrowText));
        int pw = Mth.clamp(contentW + 24, 132, Math.min(width - 20, 290));
        int ph = 30;
        int px = cx - pw / 2;
        int py = cy - OUTER_RADIUS - ph - 12;

        // Compact walnut-and-brass instrument plaque
        g.fill(px, py, px + pw, py + ph, GolemGui.WOOD_DARK);
        g.fill(px + 1, py + 1, px + pw - 1, py + ph - 1, GolemGui.BRASS_DARK);
        g.fill(px + 2, py + 2, px + pw - 2, py + ph - 2, GolemGui.BRASS);
        g.fill(px + 3, py + 3, px + pw - 3, py + ph - 3, 0xEC241810);
        // Brass rivets
        g.fill(px + 5, py + 5, px + 7, py + 7, GolemGui.COPPER);
        g.fill(px + pw - 7, py + 5, px + pw - 5, py + 7, GolemGui.COPPER);

        GolemGui.drawFittedCentered(g, font, blockName, cx, py + 6, pw - 20, GolemGui.PARCHMENT, true);
        int subColor = changed ? GolemGui.CYAN_CORE : GolemGui.BRASS_L;
        GolemGui.drawFittedCentered(g, font, arrowText, cx, py + 17, pw - 16, subColor, true);
    }

    private void drawBottomHint(GuiGraphics g, int cx, int cy) {
        Component keyName = GolemKeys.caliperKeyDisplayName();
        Component hint = Component.translatable("gui.golem_logix.caliper.rotate.hint", keyName);
        int hw = Math.min(width - 20, font.width(hint) + 18);
        int hh = 15;
        int hx = cx - hw / 2;
        int hy = cy + OUTER_RADIUS + 12;

        g.fill(hx, hy, hx + hw, hy + hh, 0xCC160F0A);
        g.fill(hx, hy, hx + hw, hy + 1, GolemGui.BRASS_DARK);
        g.fill(hx, hy + hh - 1, hx + hw, hy + hh, GolemGui.BRASS_DARK);
        g.fill(hx, hy, hx + 1, hy + hh, GolemGui.BRASS_DARK);
        g.fill(hx + hw - 1, hy, hx + hw, hy + hh, GolemGui.BRASS_DARK);
        GolemGui.drawFittedCentered(g, font, hint, cx, hy + 4, hw - 10, GolemGui.HINT_TEXT, true);
    }

    private void updateHoverFromMouse(double mouseX, double mouseY) {
        double dx = mouseX - width / 2.0;
        double dy = mouseY - height / 2.0;
        boolean moved = Double.isNaN(lastMouseX) || Math.abs(mouseX - lastMouseX) > 0.5 || Math.abs(mouseY - lastMouseY) > 0.5;
        lastMouseX = mouseX;
        lastMouseY = mouseY;

        int sector = CaliperRotations.sectorForOffset(dx, dy, candidates.size(), DEADZONE_PX);
        if (sector >= 0) {
            if (moved || !wheelSelection) {
                wheelSelection = false;
                setSelectedIndex(sector);
            }
        } else if (!wheelSelection && moved && currentIndex >= 0) {
            // Returning into the central deadzone rests on current state unless scroll-wheel selected
            selectedIndex = currentIndex;
        }
    }

    private void setSelectedIndex(int next) {
        if (next >= 0 && next < candidates.size() && next != selectedIndex) {
            selectedIndex = next;
            if (minecraft != null) {
                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.55f, 0.18f));
            }
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0.0 || candidates.isEmpty()) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int delta = scrollY > 0 ? -1 : 1;
        wheelSelection = true;
        setSelectedIndex(CaliperRotations.stepIndex(selectedIndex, delta, candidates.size()));
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            cancelAndClose();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            updateHoverFromMouse(mouseX, mouseY);
            commitAndClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (GolemKeys.CALIPER_ROTATE.matchesMouse(button)) {
            commitAndClose();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            cancelAndClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (GolemKeys.CALIPER_ROTATE.matches(keyCode, scanCode)) {
            commitAndClose();
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    private void commitAndClose() {
        if (committedOrCancelled) {
            return;
        }
        committedOrCancelled = true;
        if (selectedIndex >= 0 && selectedIndex < candidates.size() && selectedIndex != currentIndex) {
            PacketDistributor.sendToServer(new CaliperRotatePayload(targetPos, selectedIndex));
        }
        onClose();
    }

    private void cancelAndClose() {
        if (committedOrCancelled) {
            return;
        }
        committedOrCancelled = true;
        onClose();
    }

    private static boolean isRotateKeyDown(Minecraft mc) {
        InputConstants.Key key = GolemKeys.CALIPER_ROTATE.getKey();
        if (key.equals(InputConstants.UNKNOWN)) {
            return false;
        }
        long handle = mc.getWindow().getWindow();
        if (key.getType() == InputConstants.Type.KEYSYM) {
            return InputConstants.isKeyDown(handle, key.getValue());
        }
        if (key.getType() == InputConstants.Type.MOUSE) {
            return GLFW.glfwGetMouseButton(handle, key.getValue()) == GLFW.GLFW_PRESS;
        }
        return false;
    }

    /**
     * Checks whether {@code state} emits any baked model quads (blocks like chests/banners render via BER only
     * and gracefully fall back to a scaled item icon in the dial lens).
     */
    private static boolean hasBakedQuads(BlockState state) {
        if (state.getRenderShape() != RenderShape.MODEL) {
            return false;
        }
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        RandomSource rand = RandomSource.create(42L);
        for (Direction side : SIDES) {
            if (!model.getQuads(state, side, rand, ModelData.EMPTY, null).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean isMountedValve(BlockState state) {
        return state.getBlock() instanceof CryoVoidValveBlock
                && state.hasProperty(CryoVoidValveBlock.ATTACHED)
                && state.getValue(CryoVoidValveBlock.ATTACHED);
    }

    private static double sectorAngleRad(int index, int count) {
        return (Math.PI * 2.0 * index) / Math.max(1, count);
    }

    private static String shortBadgeFor(CaliperRotations.RotationCandidate candidate) {
        BlockState st = candidate.state();
        if (st.getBlock() instanceof PatternProviderBlock && st.hasProperty(PatternProviderBlock.OUTPUT)) {
            ProviderOutput out = st.getValue(PatternProviderBlock.OUTPUT);
            if (out == ProviderOutput.ALL) {
                return "ALL";
            }
        }
        if (st.hasProperty(BlockStateProperties.ROTATION_16)) {
            return switch (st.getValue(BlockStateProperties.ROTATION_16)) {
                case 8 -> "N";
                case 10 -> "NE";
                case 12 -> "E";
                case 14 -> "SE";
                case 0 -> "S";
                case 2 -> "SW";
                case 4 -> "W";
                case 6 -> "NW";
                default -> Integer.toString(st.getValue(BlockStateProperties.ROTATION_16));
            };
        }
        Direction dir = candidate.direction();
        if (dir != null) {
            return switch (dir) {
                case NORTH -> "N";
                case EAST -> "E";
                case SOUTH -> "S";
                case WEST -> "W";
                case UP -> "UP";
                case DOWN -> "DN";
            };
        }
        if (st.hasProperty(BlockStateProperties.AXIS)) {
            return st.getValue(BlockStateProperties.AXIS).getName().toUpperCase(java.util.Locale.ROOT);
        }
        if (st.hasProperty(BlockStateProperties.HORIZONTAL_AXIS)) {
            return st.getValue(BlockStateProperties.HORIZONTAL_AXIS).getName().toUpperCase(java.util.Locale.ROOT);
        }
        String raw = candidate.label().getString();
        return raw.length() <= 3 ? raw.toUpperCase(java.util.Locale.ROOT) : raw.substring(0, 3).toUpperCase(java.util.Locale.ROOT);
    }

    /** Rasterizes a crisp pixel-symmetric filled disc centered at {@code (cx, cy)} with radius {@code r}. */
    private static void drawDisc(GuiGraphics g, int cx, int cy, int r, int color) {
        if (r <= 0) {
            return;
        }
        int r2 = r * r;
        for (int dy = -r; dy <= r; dy++) {
            int dx = (int) Math.floor(Math.sqrt(r2 - dy * dy));
            g.fill(cx - dx, cy + dy, cx + dx + 1, cy + dy + 1, color);
        }
    }

    /** Draws a 1px radial line segment from {@code rInner} to {@code rOuter} at clockwise angle {@code rad} (0 = 12 o'clock). */
    private static void drawRadialLine(GuiGraphics g, int cx, int cy, double rad, int rInner, int rOuter, int color) {
        double sx = Math.sin(rad);
        double cyDir = -Math.cos(rad);
        int steps = Math.max(1, (rOuter - rInner) * 2);
        for (int i = 0; i <= steps; i++) {
            double r = rInner + (rOuter - rInner) * (i / (double) steps);
            int x = cx + (int) Math.round(sx * r);
            int y = cy + (int) Math.round(cyDir * r);
            g.fill(x, y, x + 1, y + 1, color);
        }
    }
}
