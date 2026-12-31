package com.svo.mod.event;

import com.svo.mod.SvoMod;
import com.svo.mod.entity.RTSSoldierEntity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Враждебные (монстры) мобы выбирают целью подконтрольных игроку солдат.
 * Цель выставляется напрямую в {@link Mob#setTarget(LivingEntity)}, чтобы работали
 * штатные цели атаки мобов (зомби, скелеты и т.д.).
 */
@Mod.EventBusSubscriber(modid = SvoMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class HostileTargetingEvents {
    private static final int CHECK_INTERVAL = 10;
    private static final double MIN_SEARCH_RANGE = 16.0D;
    private static final double MAX_SEARCH_RANGE = 48.0D;

    private HostileTargetingEvents() {}

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || !(mob instanceof Enemy)) {
            return;
        }
        if (mob.level().isClientSide || !mob.isAlive()) {
            return;
        }
        if ((mob.tickCount + mob.getId()) % CHECK_INTERVAL != 0) {
            return;
        }
        LivingEntity current = mob.getTarget();
        if (current instanceof RTSSoldierEntity soldier && soldier.isAlive()) {
            return;
        }
        RTSSoldierEntity soldier = findNearestSoldier(mob);
        if (soldier != null && mob.canAttack(soldier)) {
            mob.setTarget(soldier);
        }
    }

    @Nullable
    private static RTSSoldierEntity findNearestSoldier(Mob mob) {
        double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
        range = Math.max(MIN_SEARCH_RANGE, Math.min(MAX_SEARCH_RANGE, range));
        AABB area = mob.getBoundingBox().inflate(range);
        List<RTSSoldierEntity> soldiers = mob.level().getEntitiesOfClass(
                RTSSoldierEntity.class, area, LivingEntity::isAlive);
        RTSSoldierEntity nearest = null;
        double nearestDist = Double.MAX_VALUE;
        for (RTSSoldierEntity soldier : soldiers) {
            double dist = mob.distanceToSqr(soldier);
            if (dist <= range * range && dist < nearestDist) {
                nearestDist = dist;
                nearest = soldier;
            }
        }
        return nearest;
    }
}
