package com.svo.mod.client;

import com.svo.mod.SvoMod;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

/**
 * Камера и отрисовка рук в RTS-режиме: свободная орбитальная камера над картой.
 */
@Mod.EventBusSubscriber(modid = SvoMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RtsClientEvents {
    private static final Method CAMERA_SET_POSITION = resolveCameraSetPosition();

    private RtsClientEvents() {}

    private static Method resolveCameraSetPosition() {
        // В dev-окружении официальные имена, в production Forge — SRG-имена.
        for (String name : new String[]{"setPosition", "m_90581_"}) {
            try {
                Method method = Camera.class.getDeclaredMethod(name, Vec3.class);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
            }
        }
        throw new IllegalStateException("Camera.setPosition(Vec3) not found");
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!RtsMode.isActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        event.setYaw(RtsMode.getYaw());
        event.setPitch(RtsMode.getPitch());
        event.setRoll(0.0F);
        Vec3 cameraPos = RtsMode.getCameraPosition();
        try {
            CAMERA_SET_POSITION.invoke(event.getCamera(), cameraPos);
        } catch (IllegalAccessException | InvocationTargetException e) {
            SvoMod.LOGGER.error("SVO: failed to move RTS camera", e);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (RtsMode.isActive()) {
            event.setCanceled(true);
        }
    }
}
