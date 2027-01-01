package com.svo.mod.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.glfw.GLFW;

import javax.annotation.Nullable;

/**
 * Клиентское состояние RTS-режима: свободная камера над картой,
 * перемещение стрелками и перетаскиванием зажатым колесом мыши, зум колесом
 * и проекция мира на экран.
 */
@OnlyIn(Dist.CLIENT)
public final class RtsMode {
    public static final double DEFAULT_DISTANCE = 24.0D;
    public static final double MIN_DISTANCE = 10.0D;
    public static final double MAX_DISTANCE = 48.0D;
    /** Стартовый наклон: 75° от горизонта вниз (15° от вертикали). */
    public static final float DEFAULT_PITCH = 75.0F;
    /** Стартовый поворот: 15° влево от оси юг (+Z). */
    public static final float DEFAULT_YAW = -15.0F;
    public static final float MIN_PITCH = 15.0F;
    public static final float MAX_PITCH = 89.0F;

    private static final double ZOOM_STEP = 3.0D;
    /** Ширина краевой зоны (GUI-пиксели), у края экрана камера едет сама, как в Dota. */
    private static final double EDGE_MARGIN = 8.0D;

    private static boolean active;
    private static double distance = DEFAULT_DISTANCE;
    private static float yaw = DEFAULT_YAW;
    private static float pitch = DEFAULT_PITCH;
    private static double focusX;
    private static double focusY;
    private static double focusZ;

    private RtsMode() {}

    public static boolean isActive() {
        return active;
    }

    /** Включает RTS-камеру и ставит точку фокуса на позицию игрока. */
    public static void activate(Vec3 focus) {
        active = true;
        distance = DEFAULT_DISTANCE;
        yaw = DEFAULT_YAW;
        pitch = DEFAULT_PITCH;
        focusX = focus.x;
        focusY = focus.y;
        focusZ = focus.z;
    }

    public static void deactivate() {
        active = false;
        distance = DEFAULT_DISTANCE;
        yaw = DEFAULT_YAW;
        pitch = DEFAULT_PITCH;
    }

    public static float getYaw() {
        return yaw;
    }

    public static float getPitch() {
        return pitch;
    }

    public static Vec3 getFocus() {
        return new Vec3(focusX, focusY, focusZ);
    }

    public static void zoom(double scrollDelta) {
        distance = Mth.clamp(distance - scrollDelta * ZOOM_STEP, MIN_DISTANCE, MAX_DISTANCE);
    }

    /**
     * Перемещение камеры перетаскиванием зажатым колесом мыши (camera grip как в Dota):
     * точка мира под курсором «прилипает» к нему, поэтому камера едет в сторону,
     * противоположную движению мыши (тянешь мышь влево — камера едет вправо).
     */
    public static void panByPixels(double deltaX, double deltaY, int viewportHeight, double fov) {
        if (!active || viewportHeight <= 0) {
            return;
        }
        double unitsPerPixel = 2.0D * distance * Math.tan(Math.toRadians(fov) * 0.5D) / viewportHeight;
        double yawRad = Math.toRadians(yaw);
        double fx = -Math.sin(yawRad);
        double fz = Math.cos(yawRad);
        double rx = -Math.cos(yawRad);
        double rz = -Math.sin(yawRad);
        focusX += (-rx * deltaX + fx * deltaY) * unitsPerPixel;
        focusZ += (-rz * deltaX + fz * deltaY) * unitsPerPixel;
    }

    /**
     * Перемещение камеры стрелками (в сторону нажатой стрелки) раз в игровой тик.
     * WASD свободны: камера ими не управляется.
     */
    public static void tickControls(Minecraft mc) {
        if (!active || mc.player == null) {
            return;
        }
        long window = mc.getWindow().getWindow();

        double forward = 0.0D;
        double strafe = 0.0D;
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_UP)) {
            forward += 1.0D;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_DOWN)) {
            forward -= 1.0D;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT)) {
            strafe += 1.0D;
        }
        if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT)) {
            strafe -= 1.0D;
        }
        if (forward != 0.0D || strafe != 0.0D) {
            moveFocus(forward, strafe);
        }

        // Фокус может только подниматься вслед за рельефом (например, на холм),
        // но никогда не опускается: иначе камера «проваливается» под землю.
        // WORLD_SURFACE — тип высотной карты, который синхронизируется на клиент.
        if (mc.level != null) {
            int bx = Mth.floor(focusX);
            int bz = Mth.floor(focusZ);
            if (mc.level.hasChunk(bx >> 4, bz >> 4)) {
                int top = mc.level.getHeight(Heightmap.Types.WORLD_SURFACE, bx, bz);
                int minY = mc.level.getMinBuildHeight();
                int maxY = mc.level.getMaxBuildHeight();
                if (top >= minY && top <= maxY && top > focusY) {
                    focusY += (top - focusY) * 0.15D;
                }
            }
        }
    }

    /** Двигает фокус камеры по земле: forward — вперёд/вверх по экрану, strafe — вправо по экрану. */
    private static void moveFocus(double forward, double strafe) {
        double yawRad = Math.toRadians(yaw);
        // Взгляд на землю: forward = (-sin(yaw), 0, cos(yaw)), right = (-cos(yaw), 0, -sin(yaw)).
        double fx = -Math.sin(yawRad);
        double fz = Math.cos(yawRad);
        double rx = -Math.cos(yawRad);
        double rz = -Math.sin(yawRad);
        double dx = fx * forward + rx * strafe;
        double dz = fz * forward + rz * strafe;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len <= 1.0E-6D) {
            return;
        }
        // Диагональ не быстрее прямой, а частичное нажатие (край экрана) — плавнее.
        double strength = Math.min(1.0D, len);
        dx /= len;
        dz /= len;
        double speed = Math.max(0.25D, distance * 0.025D) * strength;
        focusX += dx * speed;
        focusZ += dz * speed;
    }

    /**
     * Панорамирование у краёв экрана (edge pan как в Dota): чем ближе курсор к краю,
     * тем быстрее камера едет в эту сторону.
     */
    public static void edgePan(double mouseX, double mouseY, int viewportWidth, int viewportHeight) {
        if (!active || viewportWidth <= 0 || viewportHeight <= 0) {
            return;
        }
        double left = clampStrength((EDGE_MARGIN - mouseX) / EDGE_MARGIN);
        double right = clampStrength((mouseX - (viewportWidth - EDGE_MARGIN)) / EDGE_MARGIN);
        double top = clampStrength((EDGE_MARGIN - mouseY) / EDGE_MARGIN);
        double bottom = clampStrength((mouseY - (viewportHeight - EDGE_MARGIN)) / EDGE_MARGIN);
        double forward = top - bottom;
        double strafe = right - left;
        if (forward != 0.0D || strafe != 0.0D) {
            moveFocus(forward, strafe);
        }
    }

    private static double clampStrength(double value) {
        return Math.max(0.0D, Math.min(1.0D, value));
    }

    /** Направление взгляда камеры. */
    public static Vec3 getLookDirection() {
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        double cosPitch = Math.cos(pitchRad);
        return new Vec3(
                -Math.sin(yawRad) * cosPitch,
                -Math.sin(pitchRad),
                Math.cos(yawRad) * cosPitch);
    }

    private static Vec3 getRightVector() {
        double yawRad = Math.toRadians(yaw);
        return new Vec3(-Math.cos(yawRad), 0.0D, -Math.sin(yawRad));
    }

    private static Vec3 getUpVector() {
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        return new Vec3(
                -Math.sin(yawRad) * Math.sin(pitchRad),
                Math.cos(pitchRad),
                Math.cos(yawRad) * Math.sin(pitchRad));
    }

    /** Позиция камеры: за фокусом вдоль обратного направления взгляда. */
    public static Vec3 getCameraPosition() {
        Vec3 focus = getFocus();
        return focus.subtract(getLookDirection().scale(distance));
    }

    /** Луч из камеры через точку экрана. */
    public static Vec3 screenDirection(double mouseX, double mouseY, int width, int height, double fov) {
        double aspect = (double) width / (double) height;
        double tanHalfFov = Math.tan(Math.toRadians(fov) * 0.5D);
        double ndcX = (mouseX / (double) width) * 2.0D - 1.0D;
        double ndcY = 1.0D - (mouseY / (double) height) * 2.0D;
        return getLookDirection()
                .add(getRightVector().scale(ndcX * aspect * tanHalfFov))
                .add(getUpVector().scale(ndcY * tanHalfFov))
                .normalize();
    }

    /**
     * Проецирует точку мира на экран.
     * @return {screenX, screenY, distanceAlongView} или {@code null}, если точка позади камеры.
     */
    @Nullable
    public static double[] project(Vec3 worldPos, int width, int height, double fov) {
        Vec3 relative = worldPos.subtract(getCameraPosition());
        Vec3 forward = getLookDirection();
        Vec3 right = getRightVector();
        Vec3 up = getUpVector();
        double z = relative.dot(forward);
        if (z <= 0.05D) {
            return null;
        }
        double x = relative.dot(right);
        double y = relative.dot(up);
        double aspect = (double) width / (double) height;
        double tanHalfFov = Math.tan(Math.toRadians(fov) * 0.5D);
        double ndcX = (x / z) / (aspect * tanHalfFov);
        double ndcY = (y / z) / tanHalfFov;
        double screenX = (ndcX + 1.0D) * 0.5D * width;
        double screenY = (1.0D - ndcY) * 0.5D * height;
        return new double[]{screenX, screenY, z};
    }
}
