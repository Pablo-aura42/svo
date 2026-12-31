package com.svo.mod.entity.ai;

import com.svo.mod.entity.RTSSoldierEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/**
 * Идёт к точке, полученной от игрока. Перестраивает путь, если навигация завершилась
 * раньше времени или застряла.
 */
public class MoveToClickGoal extends Goal {
    private static final double ARRIVE_DIST_SQR = 1.7D * 1.7D;
    private static final int REPATH_INTERVAL = 30;
    private static final int FAILED_REPATH_INTERVAL = 10;

    private final RTSSoldierEntity soldier;
    private int repathCooldown;

    public MoveToClickGoal(RTSSoldierEntity soldier) {
        this.soldier = soldier;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        return this.soldier.getMoveTarget() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return this.soldier.getMoveTarget() != null;
    }

    @Override
    public void start() {
        this.repath();
    }

    @Override
    public void tick() {
        Vec3 target = this.soldier.getMoveTarget();
        if (target == null) {
            return;
        }
        if (this.soldier.position().distanceToSqr(target) <= ARRIVE_DIST_SQR) {
            this.soldier.clearMoveTarget();
            return;
        }
        if (--this.repathCooldown <= 0 || this.soldier.getNavigation().isDone()) {
            this.repath();
        }
    }

    private void repath() {
        Vec3 target = this.soldier.getMoveTarget();
        if (target == null) {
            return;
        }
        boolean success = this.soldier.getNavigation().moveTo(target.x, target.y, target.z, 1.0D);
        this.repathCooldown = success ? REPATH_INTERVAL : FAILED_REPATH_INTERVAL;
    }

    @Override
    public void stop() {
        this.soldier.getNavigation().stop();
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }
}
