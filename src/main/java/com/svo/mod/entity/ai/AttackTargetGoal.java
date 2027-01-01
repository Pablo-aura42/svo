package com.svo.mod.entity.ai;

import com.svo.mod.entity.AttackMode;
import com.svo.mod.entity.RTSSoldierEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.EnumSet;

/**
 * Преследует цель, выданную игроком. Для ближнего боя подходит на дистанцию удара,
 * для огнестрела — выходит на дистанцию стрельбы ствола, проверяет линию огня,
 * останавливается, прицеливается и стреляет (логика выстрела в {@link RTSSoldierEntity}).
 */
public class AttackTargetGoal extends Goal {
    private static final int ATTACK_COOLDOWN = 20;
    private static final int REPATH_INTERVAL = 10;

    private final RTSSoldierEntity soldier;
    private int attackCooldown;
    private int repathCooldown;

    public AttackTargetGoal(RTSSoldierEntity soldier) {
        this.soldier = soldier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    private static boolean isValidTarget(RTSSoldierEntity soldier, @Nullable Entity target) {
        if (target == null || target == soldier || !target.isAlive() || target.isRemoved()) {
            return false;
        }
        if (soldier.isFriendlyTo(target)) {
            return false;
        }
        if (target instanceof Player player && player.isSpectator()) {
            return false;
        }
        double maxDist = 64.0D;
        if (soldier.resolveAttackMode() == AttackMode.RANGED) {
            maxDist = Math.max(maxDist, Math.min(144.0D, soldier.getAttackRange() + 16.0D));
        }
        return soldier.distanceToSqr(target) <= maxDist * maxDist;
    }

    @Override
    public boolean canUse() {
        return isValidTarget(this.soldier, this.soldier.getAttackTargetEntity());
    }

    @Override
    public boolean canContinueToUse() {
        return isValidTarget(this.soldier, this.soldier.getAttackTargetEntity());
    }

    @Override
    public void start() {
        this.attackCooldown = 0;
        this.repathCooldown = 0;
    }

    @Override
    public void stop() {
        this.soldier.getNavigation().stop();
        this.soldier.stopRangedCombat();
        if (!isValidTarget(this.soldier, this.soldier.getAttackTargetEntity())) {
            this.soldier.clearAttackTarget();
        }
    }

    @Override
    public void tick() {
        Entity target = this.soldier.getAttackTargetEntity();
        if (!isValidTarget(this.soldier, target)) {
            return;
        }
        if (this.soldier.resolveAttackMode() == AttackMode.RANGED) {
            this.tickRanged(target);
        } else {
            this.tickMelee(target);
        }
    }

    private void tickRanged(Entity target) {
        // Прицеливание по yaw/pitch делает сам солдат в tickRangedAttack (с баллистикой),
        // LookControl не используем: он крутит только yHeadRot, а TACZ стреляет по yRot.
        double range = Math.max(1.0D, this.soldier.getAttackRange());
        boolean inRange = this.soldier.distanceToSqr(target) <= range * range;
        if (inRange && hasLineOfFire(this.soldier, target)) {
            // Остановка, прицеливание и огонь по цели.
            this.soldier.getNavigation().stop();
            this.soldier.setAiming(true);
            this.soldier.tickRangedAttack(target);
            return;
        }
        this.soldier.stopRangedCombat();
        if (--this.repathCooldown <= 0 || this.soldier.getNavigation().isDone()) {
            this.soldier.getNavigation().moveTo(target, 1.0D);
            this.repathCooldown = REPATH_INTERVAL;
        }
    }

    private void tickMelee(Entity target) {
        this.soldier.stopRangedCombat();
        this.soldier.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (this.attackCooldown > 0) {
            this.attackCooldown--;
        }
        double reach = 1.0D + (this.soldier.getBbWidth() + target.getBbWidth()) * 0.5D;
        if (this.soldier.distanceToSqr(target) <= reach * reach) {
            this.soldier.getNavigation().stop();
            if (this.attackCooldown <= 0) {
                this.soldier.doHurtTarget(target);
                this.attackCooldown = ATTACK_COOLDOWN;
            }
        } else if (--this.repathCooldown <= 0 || this.soldier.getNavigation().isDone()) {
            this.soldier.getNavigation().moveTo(target, 1.0D);
            this.repathCooldown = REPATH_INTERVAL;
        }
    }

    /** Есть ли прямая видимость от глаз солдата до центра цели по блокам. */
    private static boolean hasLineOfFire(RTSSoldierEntity soldier, Entity target) {
        Vec3 from = soldier.getEyePosition();
        Vec3 to = target.getBoundingBox().getCenter();
        BlockHitResult hit = soldier.level().clip(new ClipContext(
                from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, soldier));
        return hit.getType() == HitResult.Type.MISS;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
