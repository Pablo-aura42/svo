package com.svo.mod.client;

import com.svo.mod.client.screen.RtsCommandScreen;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class RtsScreenOpener {
    private RtsScreenOpener() {}

    public static void open() {
        Minecraft.getInstance().setScreen(new RtsCommandScreen());
    }
}
