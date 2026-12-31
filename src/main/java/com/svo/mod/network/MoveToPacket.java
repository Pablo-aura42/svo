package com.svo.mod.network;

import com.svo.mod.entity.RTSSoldierEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Клиент → сервер: приказ выбранным юнитам идти в точку.
 */
public class MoveToPacket {
    private final int[] entityIds;
    private final double x;
    private final double y;
    private final double z;

    public MoveToPacket(int[] entityIds, double x, double y, double z) {
        this.entityIds = entityIds;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public static void encode(MoveToPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityIds.length);
        for (int id : msg.entityIds) {
            buf.writeVarInt(id);
        }
        buf.writeDouble(msg.x);
        buf.writeDouble(msg.y);
        buf.writeDouble(msg.z);
    }

    public static MoveToPacket decode(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        int[] ids = new int[count];
        for (int i = 0; i < count; i++) {
            ids[i] = buf.readVarInt();
        }
        return new MoveToPacket(ids, buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ServerPlayer sender = ctx.getSender();
        if (sender == null) {
            return;
        }
        Vec3 target = new Vec3(this.x, this.y, this.z);
        for (int id : this.entityIds) {
            Entity entity = sender.serverLevel().getEntity(id);
            if (entity instanceof RTSSoldierEntity soldier && soldier.isOwnedBy(sender)) {
                soldier.commandMoveTo(target);
            }
        }
    }
}
