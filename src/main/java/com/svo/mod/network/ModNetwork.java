package com.svo.mod.network;

import com.svo.mod.SvoMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class ModNetwork {
    private static final String PROTOCOL_VERSION = "3";

    public static final SimpleChannel CHANNEL = NetworkRegistry.ChannelBuilder
            .named(new ResourceLocation(SvoMod.MODID, "main"))
            .networkProtocolVersion(() -> PROTOCOL_VERSION)
            .clientAcceptedVersions(PROTOCOL_VERSION::equals)
            .serverAcceptedVersions(PROTOCOL_VERSION::equals)
            .simpleChannel();

    private ModNetwork() {}

    public static void register() {
        int id = 0;
        CHANNEL.messageBuilder(MoveToPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(MoveToPacket::encode)
                .decoder(MoveToPacket::decode)
                .consumerMainThread(MoveToPacket::handle)
                .add();
        CHANNEL.messageBuilder(AttackEntityPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(AttackEntityPacket::encode)
                .decoder(AttackEntityPacket::decode)
                .consumerMainThread(AttackEntityPacket::handle)
                .add();
    }

    public static void sendToServer(Object message) {
        CHANNEL.sendToServer(message);
    }
}
