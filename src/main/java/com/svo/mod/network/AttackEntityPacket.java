package com.svo.mod.network;

import com.svo.mod.entity.AttackMode;
import com.svo.mod.entity.RTSSoldierEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * Клиент → сервер: приказ выбранным юнитам атаковать сущность.
 * Включает тип атаки (авто/ближний/огнестрел) и желаемую дистанцию стрельбы
 * (0 — автоматически по стволу).
 */
public class AttackEntityPacket {
    private static final double MAX_STANDOFF_DISTANCE = 128.0D;

    private final int[] entityIds;
    private final int targetId;
    private final AttackMode attackMode;
    private final double standoffDistance;

    public AttackEntityPacket(int[] entityIds, int targetId) {
        this(entityIds, targetId, AttackMode.AUTO, 0.0D);
    }

    public AttackEntityPacket(int[] entityIds, int targetId, AttackMode attackMode, double standoffDistance) {
        this.entityIds = entityIds;
        this.targetId = targetId;
        this.attackMode = attackMode == null ? AttackMode.AUTO : attackMode;
        this.standoffDistance = Double.isFinite(standoffDistance) && standoffDistance > 0.0D
                ? Math.min(standoffDistance, MAX_STANDOFF_DISTANCE)
                : 0.0D;
    }

    public static void encode(AttackEntityPacket msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityIds.length);
        for (int id : msg.entityIds) {
            buf.writeVarInt(id);
        }
        buf.writeVarInt(msg.targetId);
        buf.writeByte(msg.attackMode.ordinal());
        buf.writeDouble(msg.standoffDistance);
    }

    public static AttackEntityPacket decode(FriendlyByteBuf buf) {
        int count = buf.readVarInt();
        int[] ids = new int[count];
        for (int i = 0; i < count; i++) {
            ids[i] = buf.readVarInt();
        }
        int targetId = buf.readVarInt();
        AttackMode mode = AttackMode.byOrdinal(buf.readUnsignedByte());
        double distance = buf.readDouble();
        return new AttackEntityPacket(ids, targetId, mode, distance);
    }

    public void handle(Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ServerPlayer sender = ctx.getSender();
        if (sender == null) {
            return;
        }
        Entity target = sender.serverLevel().getEntity(this.targetId);
        if (target == null || target == sender || !target.isAlive() || target.isRemoved()) {
            return;
        }
        if (target instanceof RTSSoldierEntity targetSoldier && targetSoldier.isOwnedBy(sender)) {
            return;
        }
        for (int id : this.entityIds) {
            Entity entity = sender.serverLevel().getEntity(id);
            if (entity instanceof RTSSoldierEntity soldier
                    && soldier != target
                    && soldier.isOwnedBy(sender)) {
                soldier.commandAttack(target, this.attackMode, this.standoffDistance);
            }
        }
    }
}
