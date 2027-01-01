package com.svo.mod.client.screen;

import com.svo.mod.client.RtsMode;
import com.svo.mod.entity.RTSSoldierEntity;
import com.svo.mod.network.AttackEntityPacket;
import com.svo.mod.network.ModNetwork;
import com.svo.mod.network.MoveToPacket;
import com.svo.mod.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * RTS-экран планшета: прозрачный оверлей без затемнения и паузы.
 * ЛКМ — выбор юнита/рамкой, ПКМ — приказ выбранным (или всем рядом),
 * стрелки и перетаскивание зажатым колесом мыши — движение камеры.
 */
@OnlyIn(Dist.CLIENT)
public class RtsCommandScreen extends Screen {
    private static final double COMMAND_RADIUS = 96.0D;
    private static final double RAY_DISTANCE = 256.0D;
    private static final double DRAG_THRESHOLD_SQR = 16.0D;

    private final Set<Integer> selectedIds = new HashSet<>();
    private boolean dragging;
    private double dragStartX;
    private double dragStartY;
    private double dragCurrentX;
    private double dragCurrentY;
    private boolean middleDragging;

    public RtsCommandScreen() {
        super(Component.translatable("screen.svo.rts_title"));
    }

    @Override
    protected void init() {
        Minecraft mc = this.minecraft;
        if (mc != null && mc.player != null) {
            RtsMode.activate(mc.player.position());
        } else {
            RtsMode.activate(Vec3.ZERO);
        }
    }

    @Override
    public void tick() {
        Minecraft mc = this.minecraft;
        if (mc == null || mc.player == null || !isHoldingTablet(mc.player)) {
            this.onClose();
            return;
        }
        RtsMode.tickControls(mc);
        if (!middleDragging) {
            double guiScale = (double) mc.getWindow().getGuiScaledWidth()
                    / (double) mc.getWindow().getScreenWidth();
            double mouseX = mc.mouseHandler.xpos() * guiScale;
            double mouseY = mc.mouseHandler.ypos() * guiScale;
            RtsMode.edgePan(mouseX, mouseY, this.width, this.height);
        }
        selectedIds.removeIf(id -> {
            if (mc.level == null) {
                return true;
            }
            Entity entity = mc.level.getEntity(id);
            return !(entity instanceof RTSSoldierEntity soldier
                    && soldier.isAlive() && soldier.isOwnedBy(mc.player));
        });
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        // Без затемнения: мир должен быть хорошо виден в RTS-режиме.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        Minecraft mc = this.minecraft;
        if (mc == null || mc.player == null || mc.level == null) {
            return;
        }
        renderUnitMarkers(graphics, mc, partialTick);

        graphics.drawString(this.font, Component.translatable("screen.svo.rts_hint"),
                8, 8, 0xFFFFFF, true);
        graphics.drawString(this.font, Component.translatable("screen.svo.rts_hint2"),
                8, 20, 0xFFFFFF, true);
        graphics.drawString(this.font,
                Component.translatable("screen.svo.rts_selected", selectedIds.size()),
                8, 32, 0xFFD84A, true);

        if (dragging) {
            int x1 = (int) Math.round(Math.min(dragStartX, dragCurrentX));
            int y1 = (int) Math.round(Math.min(dragStartY, dragCurrentY));
            int x2 = (int) Math.round(Math.max(dragStartX, dragCurrentX));
            int y2 = (int) Math.round(Math.max(dragStartY, dragCurrentY));
            graphics.fill(x1, y1, x2, y2, 0x3344AAFF);
            graphics.renderOutline(x1, y1, Math.max(1, x2 - x1), Math.max(1, y2 - y1), 0xFF99CCFF);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            dragging = true;
            dragStartX = mouseX;
            dragStartY = mouseY;
            dragCurrentX = mouseX;
            dragCurrentY = mouseY;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            handleCommand(mouseX, mouseY);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE) {
            middleDragging = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && dragging) {
            dragCurrentX = mouseX;
            dragCurrentY = mouseY;
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && middleDragging) {
            double fov = this.minecraft != null ? this.minecraft.options.fov().get() : 70.0D;
            RtsMode.panByPixels(dragX, dragY, this.height, fov);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && dragging) {
            dragCurrentX = mouseX;
            dragCurrentY = mouseY;
            dragging = false;
            finishSelection(mouseX, mouseY);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_MIDDLE && middleDragging) {
            middleDragging = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollDelta) {
        RtsMode.zoom(scrollDelta);
        return true;
    }

    @Override
    public void removed() {
        RtsMode.deactivate();
        super.removed();
    }

    private void finishSelection(double mouseX, double mouseY) {
        Minecraft mc = this.minecraft;
        if (mc == null || mc.player == null || mc.level == null) {
            return;
        }
        double dx = mouseX - dragStartX;
        double dy = mouseY - dragStartY;
        boolean additive = hasShiftDown();
        if (dx * dx + dy * dy > DRAG_THRESHOLD_SQR) {
            double minX = Math.min(dragStartX, mouseX);
            double maxX = Math.max(dragStartX, mouseX);
            double minY = Math.min(dragStartY, mouseY);
            double maxY = Math.max(dragStartY, mouseY);
            if (!additive) {
                selectedIds.clear();
            }
            double fov = mc.options.fov().get();
            for (RTSSoldierEntity soldier : getOwnedSoldiers(mc)) {
                double[] screen = RtsMode.project(
                        soldier.getPosition(1.0F).add(0.0D, soldier.getBbHeight() * 0.5D, 0.0D),
                        this.width, this.height, fov);
                if (screen == null) {
                    continue;
                }
                if (screen[0] >= minX && screen[0] <= maxX
                        && screen[1] >= minY && screen[1] <= maxY) {
                    selectedIds.add(soldier.getId());
                }
            }
            return;
        }

        HitResult hit = pick(mouseX, mouseY);
        if (hit instanceof EntityHitResult entityHit
                && entityHit.getEntity() instanceof RTSSoldierEntity soldier
                && soldier.isOwnedBy(mc.player)) {
            if (additive && selectedIds.contains(soldier.getId())) {
                selectedIds.remove(soldier.getId());
            } else {
                if (!additive) {
                    selectedIds.clear();
                }
                selectedIds.add(soldier.getId());
            }
        } else if (!additive) {
            selectedIds.clear();
        }
    }

    private void renderUnitMarkers(GuiGraphics graphics, Minecraft mc, float partialTick) {
        double fov = mc.options.fov().get();
        for (RTSSoldierEntity soldier : getOwnedSoldiers(mc)) {
            Vec3 feet = soldier.getPosition(partialTick);
            Vec3 head = feet.add(0.0D, soldier.getBbHeight(), 0.0D);
            double[] pFeet = RtsMode.project(feet, this.width, this.height, fov);
            double[] pHead = RtsMode.project(head, this.width, this.height, fov);
            if (pFeet == null || pHead == null) {
                continue;
            }
            double top = Math.min(pFeet[1], pHead[1]);
            double bottom = Math.max(pFeet[1], pHead[1]);
            double boxHeight = Math.max(12.0D, bottom - top);
            double boxWidth = Math.max(10.0D, boxHeight * 0.55D);
            int boxW = (int) Math.round(boxWidth);
            int boxH = (int) Math.round(boxHeight);
            int centerX = (int) Math.round((pFeet[0] + pHead[0]) * 0.5D);
            int x1 = centerX - boxW / 2;
            int y1 = (int) Math.round(bottom - boxHeight);
            boolean selected = selectedIds.contains(soldier.getId());
            int color = selected ? 0xFFFFD84A : 0xCC55FF66;
            if (selected) {
                graphics.fill(x1, y1, x1 + boxW, y1 + boxH, 0x33FFD84A);
            }
            graphics.renderOutline(x1, y1, boxW, boxH, color);

            float maxHealth = soldier.getMaxHealth();
            float ratio = maxHealth > 0.0F ? Math.min(1.0F, soldier.getHealth() / maxHealth) : 0.0F;
            int barY = y1 - 5;
            graphics.fill(x1, barY, x1 + boxW, barY + 3, 0xAA000000);
            graphics.fill(x1, barY, x1 + Math.round(boxW * ratio), barY + 3,
                    selected ? 0xFFFFD84A : 0xFF44DD66);
        }
    }

    private void handleCommand(double mouseX, double mouseY) {
        Minecraft mc = this.minecraft;
        if (mc == null || mc.player == null || mc.level == null) {
            return;
        }
        HitResult hit = pick(mouseX, mouseY);
        if (hit == null) {
            return;
        }
        if (hit instanceof EntityHitResult entityHit) {
            Entity target = entityHit.getEntity();
            if (isAllied(mc.player, target)) {
                return;
            }
            List<RTSSoldierEntity> soldiers = getCommandSoldiers(mc);
            if (soldiers.isEmpty()) {
                mc.player.displayClientMessage(Component.translatable("message.svo.no_soldiers"), true);
                return;
            }
            int[] ids = soldiers.stream().mapToInt(Entity::getId).toArray();
            ModNetwork.sendToServer(new AttackEntityPacket(ids, target.getId()));
            mc.player.displayClientMessage(
                    Component.translatable("message.svo.attack_order", ids.length), true);
            return;
        }
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos targetBlock = blockHit.getBlockPos().relative(blockHit.getDirection());
            Vec3 target = Vec3.atBottomCenterOf(targetBlock);
            List<RTSSoldierEntity> soldiers = getCommandSoldiers(mc);
            if (soldiers.isEmpty()) {
                mc.player.displayClientMessage(Component.translatable("message.svo.no_soldiers"), true);
                return;
            }
            int[] ids = soldiers.stream().mapToInt(Entity::getId).toArray();
            ModNetwork.sendToServer(new MoveToPacket(ids, target.x, target.y, target.z));
            mc.player.displayClientMessage(
                    Component.translatable("message.svo.move_order", ids.length), true);
        }
    }

    private HitResult pick(double mouseX, double mouseY) {
        Minecraft mc = this.minecraft;
        if (mc == null || mc.player == null || mc.level == null) {
            return null;
        }
        double fov = mc.options.fov().get();
        Vec3 origin = RtsMode.getCameraPosition();
        Vec3 dir = RtsMode.screenDirection(mouseX, mouseY, this.width, this.height, fov);
        Vec3 end = origin.add(dir.scale(RAY_DISTANCE));

        BlockHitResult blockHit = mc.level.clip(new ClipContext(
                origin, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));

        AABB searchBox = new AABB(origin, end).inflate(1.0D);
        EntityHitResult entityHit = ProjectileUtil.getEntityHitResult(
                mc.level, mc.player, origin, end, searchBox,
                entity -> entity != mc.player && entity.isPickable() && entity.isAlive());

        if (entityHit != null) {
            double entityDist = origin.distanceToSqr(entityHit.getEntity().position());
            if (blockHit.getType() != HitResult.Type.BLOCK
                    || entityDist <= origin.distanceToSqr(blockHit.getLocation()) + 1.0D) {
                return entityHit;
            }
        }
        return blockHit;
    }

    private static boolean isAllied(Player owner, Entity entity) {
        if (entity == owner) {
            return true;
        }
        return entity instanceof RTSSoldierEntity soldier && soldier.isOwnedBy(owner);
    }

    private static List<RTSSoldierEntity> getOwnedSoldiers(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            return List.of();
        }
        Vec3 focus = RtsMode.getFocus();
        AABB area = new AABB(
                focus.x - COMMAND_RADIUS, focus.y - COMMAND_RADIUS, focus.z - COMMAND_RADIUS,
                focus.x + COMMAND_RADIUS, focus.y + COMMAND_RADIUS, focus.z + COMMAND_RADIUS);
        return mc.level.getEntitiesOfClass(
                RTSSoldierEntity.class,
                area,
                soldier -> soldier.isAlive() && soldier.isOwnedBy(mc.player));
    }

    private List<RTSSoldierEntity> getSelectedSoldiers(Minecraft mc) {
        List<RTSSoldierEntity> result = new ArrayList<>();
        if (mc.level == null || mc.player == null) {
            return result;
        }
        for (int id : selectedIds) {
            Entity entity = mc.level.getEntity(id);
            if (entity instanceof RTSSoldierEntity soldier
                    && soldier.isAlive() && soldier.isOwnedBy(mc.player)) {
                result.add(soldier);
            }
        }
        return result;
    }

    private List<RTSSoldierEntity> getCommandSoldiers(Minecraft mc) {
        List<RTSSoldierEntity> selected = getSelectedSoldiers(mc);
        return selected.isEmpty() ? getOwnedSoldiers(mc) : selected;
    }

    private static boolean isHoldingTablet(Player player) {
        return player.getMainHandItem().is(ModItems.COMMAND_TABLET.get())
                || player.getOffhandItem().is(ModItems.COMMAND_TABLET.get());
    }
}
