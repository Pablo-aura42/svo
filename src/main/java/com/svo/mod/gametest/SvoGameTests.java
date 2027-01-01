package com.svo.mod.gametest;

import com.svo.mod.SvoMod;
import com.svo.mod.compat.TaczCompat;
import com.svo.mod.entity.AttackMode;
import com.svo.mod.entity.RTSSoldierEntity;
import com.svo.mod.registry.ModEntities;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraftforge.gametest.GameTestHolder;

@GameTestHolder(SvoMod.MODID)
public final class SvoGameTests {
    private SvoGameTests() {}

    @GameTest(template = "empty", timeoutTicks = 800)
    public static void combatFlowWithTacz(GameTestHelper helper) {
        if (!TaczCompat.isLoaded()) {
            SvoMod.LOGGER.info("SVO gametest: TACZ not loaded, skipping combat flow");
            helper.succeed();
            return;
        }
        RTSSoldierEntity soldier = helper.spawn(ModEntities.RTS_SOLDIER.get(), 1, 1, 4);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 7, 1, 4);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100000.0D);
        zombie.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0D);
        zombie.setHealth(100000.0F);

        final boolean[] started = {false};
        final int[] initialReserve = {0};
        final boolean[] sawShot = {false};
        final boolean[] sawDamage = {false};
        final boolean[] sawReload = {false};
        final boolean[] zombieKilled = {false};

        // onEachTick регистрируем один раз до runAfterDelay: его вызов внутри
        // runAfterDelay меняет карту запланированных задач во время итерации.
        helper.onEachTick(() -> {
            if (!started[0]) {
                return;
            }
            if (soldier.getTicksSinceLastShot() < 20) {
                sawShot[0] = true;
            }
            if (zombie.getHealth() < 100000.0F) {
                sawDamage[0] = true;
            }
            if (soldier.isReloadingAnimation() || TaczCompat.isReloading(soldier)) {
                sawReload[0] = true;
            }
            // Добиваем зомби только после завершения перезарядки: TACZ списывает патроны
            // из запаса (DummyAmmo) в момент окончания перезарядки, а смерть цели отменяет её.
            if (sawShot[0] && sawDamage[0] && sawReload[0]
                    && !TaczCompat.isReloading(soldier) && !soldier.isReloadingAnimation()
                    && !zombieKilled[0]) {
                zombieKilled[0] = true;
                zombie.hurt(zombie.damageSources().generic(), 1000000.0F);
            }
            if (zombieKilled[0] && !zombie.isAlive()) {
                if (soldier.getAttackTargetEntity() != null) {
                    return;
                }
                helper.assertTrue(initialReserve[0] > soldier.getReserveAmmo(),
                        "Reserve ammo must be consumed during combat/reload");
                helper.assertTrue(sawShot[0] && sawDamage[0] && sawReload[0],
                        "Shots, damage and reload must all happen");
                SvoMod.LOGGER.info("SVO gametest: combat flow OK");
                helper.succeed();
            }
        });

        helper.runAfterDelay(5, () -> {
            int mag = soldier.getCurrentMagazineAmmo();
            int reserve = soldier.getReserveAmmo();
            initialReserve[0] = reserve;
            SvoMod.LOGGER.info("SVO gametest: spawn soldier={} mag={} reserve={} hasRanged={}",
                    soldier, mag, reserve, soldier.hasRangedWeapon());
            if (!soldier.hasRangedWeapon() || mag <= 0 || reserve <= 0) {
                SvoMod.LOGGER.error("SVO gametest: spawn precondition failed");
            }
            soldier.commandAttack(zombie, AttackMode.RANGED, 0.0D);
            started[0] = true;
        });
    }

    /**
     * Проверка работы без TACZ или с несовместимым API TACZ: солдат спавнится без оружия,
     * приказ RANGED falls back в ближний бой, цель умирает, мод не падает.
     */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fallbackWithoutTacz(GameTestHelper helper) {
        if (TaczCompat.isLoaded()) {
            SvoMod.LOGGER.info("SVO gametest: TACZ available, skipping no-TACZ fallback");
            helper.succeed();
            return;
        }
        RTSSoldierEntity soldier = helper.spawn(ModEntities.RTS_SOLDIER.get(), 1, 1, 4);
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 4, 1, 4);
        zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(10.0D);
        zombie.setHealth(10.0F);

        final boolean[] started = {false};
        helper.onEachTick(() -> {
            if (!started[0]) {
                return;
            }
            if (!soldier.hasRangedWeapon()) {
                helper.assertTrue(soldier.getCurrentMagazineAmmo() == 0,
                        "No-TACZ soldier must have empty magazine");
                helper.assertTrue(soldier.getReserveAmmo() == 0,
                        "No-TACZ soldier must have no reserve ammo");
                helper.assertTrue(TaczCompat.shoot(soldier, null, null) == TaczCompat.ShootOutcome.OTHER,
                        "No-TACZ shoot must return OTHER");
                helper.assertTrue(TaczCompat.getEffectiveRange(TaczCompat.DEFAULT_GUN) == 0.0D,
                        "No-TACZ effective range must be 0");
                helper.assertTrue(TaczCompat.createGun(TaczCompat.DEFAULT_GUN, -1).isEmpty(),
                        "No-TACZ createGun must return empty stack");
            }
            if (!zombie.isAlive()) {
                SvoMod.LOGGER.info("SVO gametest: no-TACZ fallback flow OK");
                helper.succeed();
            }
        });

        helper.runAfterDelay(5, () -> {
            SvoMod.LOGGER.info("SVO gametest: no-TACZ spawn soldier={} hasRanged={} gunId={}",
                    soldier, soldier.hasRangedWeapon(), soldier.getGunId());
            helper.assertTrue(!soldier.hasRangedWeapon(), "No-TACZ soldier must not have ranged weapon");
            helper.assertTrue(soldier.getGunId() == null, "No-TACZ soldier must have no gun id");
            soldier.commandAttack(zombie, AttackMode.RANGED, 0.0D);
            started[0] = true;
        });
    }
}
