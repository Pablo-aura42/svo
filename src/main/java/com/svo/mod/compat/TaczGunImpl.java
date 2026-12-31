package com.svo.mod.compat;

import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.resource.pojo.data.gun.BulletData;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import com.tacz.guns.sound.SoundManager;
import com.tacz.guns.util.DefaultGunAttachments;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/**
 * Единственный класс SVO, напрямую ссылающийся на API TACZ.
 * Вызывать только после проверки {@link TaczCompat#isLoaded()}.
 */
final class TaczGunImpl {
    private TaczGunImpl() {
    }

    @Nullable
    static ResourceLocation getGunId(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) {
            return null;
        }
        ResourceLocation gunId = gun.getGunId(stack);
        if (gunId == null || DefaultAssets.EMPTY_GUN_ID.equals(gunId)) {
            return null;
        }
        return gunId;
    }

    static boolean isGunAvailable(@Nullable ResourceLocation gunId) {
        return gunId != null && TimelessAPI.getCommonGunIndex(gunId).isPresent();
    }

    static int getMagazineSize(ResourceLocation gunId) {
        return TimelessAPI.getCommonGunIndex(gunId)
                .map(index -> index.getGunData().getAmmoAmount())
                .orElse(0);
    }

    static int getCurrentAmmo(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? 0 : gun.getCurrentAmmoCount(stack);
    }

    static double getEffectiveRange(ResourceLocation gunId) {
        CommonGunIndex index = TimelessAPI.getCommonGunIndex(gunId).orElse(null);
        if (index == null) {
            return 0.0D;
        }
        String type = index.getType() == null ? "" : index.getType().toLowerCase(Locale.ROOT);
        double range = switch (type) {
            case "sniper" -> 48.0D;
            case "dmr" -> 40.0D;
            case "rifle", "mg" -> 32.0D;
            case "smg" -> 20.0D;
            case "pistol" -> 16.0D;
            case "shotgun" -> 10.0D;
            default -> 24.0D;
        };
        // Не даём заказывать стрельбу дальше, чем летит пуля (скорость * время жизни с запасом).
        BulletData bullet = index.getBulletData();
        if (bullet != null && bullet.getSpeed() > 0.0F && bullet.getLifeSecond() > 0.0F) {
            double bulletRange = bullet.getSpeed() * bullet.getLifeSecond() * 0.85D;
            range = Math.min(range, bulletRange);
        }
        return Math.max(4.0D, range);
    }

    @Nullable
    static TaczCompat.Ballistics getBallistics(ResourceLocation gunId) {
        BulletData bullet = TimelessAPI.getCommonGunIndex(gunId)
                .map(CommonGunIndex::getBulletData)
                .orElse(null);
        if (bullet == null || bullet.getSpeed() <= 0.0F) {
            return null;
        }
        return new TaczCompat.Ballistics(bullet.getSpeed(), bullet.getGravity(), bullet.getFriction());
    }

    static boolean hasDummyAmmo(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun != null && gun.useDummyAmmo(stack);
    }

    static int getDummyAmmo(ItemStack stack) {
        IGun gun = IGun.getIGunOrNull(stack);
        return gun == null ? 0 : gun.getDummyAmmoAmount(stack);
    }

    static void setDummyAmmo(ItemStack stack, int amount) {
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun != null) {
            gun.setDummyAmmoAmount(stack, Math.max(0, amount));
        }
    }

    static void drawGun(LivingEntity shooter) {
        IGunOperator.fromLivingEntity(shooter).draw(shooter::getMainHandItem);
    }

    static void aim(LivingEntity shooter, boolean aiming) {
        IGunOperator.fromLivingEntity(shooter).aim(aiming);
    }

    static void reload(LivingEntity shooter) {
        IGunOperator.fromLivingEntity(shooter).reload();
    }

    static void cancelReload(LivingEntity shooter) {
        IGunOperator.fromLivingEntity(shooter).cancelReload();
    }

    static void bolt(LivingEntity shooter) {
        IGunOperator.fromLivingEntity(shooter).bolt();
    }

    static boolean isReloading(LivingEntity shooter) {
        return IGunOperator.fromLivingEntity(shooter).getDataHolder().reloadStateType.isReloading();
    }

    static boolean isBolting(LivingEntity shooter) {
        return IGunOperator.fromLivingEntity(shooter).getDataHolder().isBolting;
    }

    static float getSynAimingProgress(LivingEntity shooter) {
        return IGunOperator.fromLivingEntity(shooter).getSynAimingProgress();
    }

    static TaczCompat.ShootOutcome shoot(LivingEntity shooter, @Nullable Float pitch, @Nullable Float yaw) {
        IGunOperator operator = IGunOperator.fromLivingEntity(shooter);
        ShootResult result;
        if (pitch == null || yaw == null) {
            // pitch/yaw не заданы — TACZ использует текущий поворот солдата.
            result = operator.shoot(null, null);
        } else {
            result = operator.shoot(() -> pitch, () -> yaw);
        }
        return switch (result) {
            case SUCCESS -> TaczCompat.ShootOutcome.SUCCESS;
            case COOL_DOWN -> TaczCompat.ShootOutcome.COOL_DOWN;
            case NO_AMMO -> TaczCompat.ShootOutcome.NO_AMMO;
            case NOT_DRAW -> TaczCompat.ShootOutcome.NOT_DRAW;
            case NEED_BOLT -> TaczCompat.ShootOutcome.NEED_BOLT;
            case IS_RELOADING -> TaczCompat.ShootOutcome.IS_RELOADING;
            case IS_DRAWING -> TaczCompat.ShootOutcome.IS_DRAWING;
            case IS_BOLTING -> TaczCompat.ShootOutcome.IS_BOLTING;
            default -> TaczCompat.ShootOutcome.OTHER;
        };
    }

    static void playShootSound(LivingEntity shooter, ItemStack gunStack) {
        sendGunSound(shooter, gunStack, SoundManager.SHOOT_3P_SOUND, 64,
                0.8F, 0.9F + shooter.getRandom().nextFloat() * 0.125F);
    }

    static void playReloadSound(LivingEntity shooter, ItemStack gunStack) {
        sendGunSound(shooter, gunStack, SoundManager.RELOAD_EMPTY_SOUND, 16, 0.8F, 1.0F);
    }

    static void playBoltSound(LivingEntity shooter, ItemStack gunStack) {
        sendGunSound(shooter, gunStack, SoundManager.BOLT_SOUND, 16, 0.8F, 1.0F);
    }

    /** Отправляет ближайшим игрокам штатный звук TACZ для ствола (gunId + displayId из стака). */
    private static void sendGunSound(LivingEntity shooter, ItemStack gunStack, String soundName,
                                     int distance, float volume, float pitch) {
        ResourceLocation gunId = getGunId(gunStack);
        if (gunId == null) {
            return;
        }
        IGun gun = IGun.getIGunOrNull(gunStack);
        ResourceLocation displayId = gun == null ? null : gun.getGunDisplayId(gunStack);
        if (displayId == null) {
            displayId = gunId;
        }
        SoundManager.sendSoundToNearby(shooter, distance, gunId, displayId, soundName, volume, pitch);
    }

    static ItemStack createGun(ResourceLocation gunId, int ammoCount) {
        CommonGunIndex index = TimelessAPI.getCommonGunIndex(gunId).orElse(null);
        if (index == null) {
            return ItemStack.EMPTY;
        }
        GunData data = index.getGunData();
        int magazineSize = data.getAmmoAmount();
        int ammo = ammoCount < 0 ? magazineSize : Math.min(ammoCount, magazineSize);
        List<FireMode> fireModes = data.getFireModeSet();
        FireMode fireMode = fireModes == null || fireModes.isEmpty() ? FireMode.UNKNOWN : fireModes.get(0);
        // Собираем ствол так же, как TACZ делает это в креативной вкладке.
        return GunItemBuilder.create()
                .setId(gunId)
                .setFireMode(fireMode)
                .setAmmoCount(ammo)
                .setHeatData(data.hasHeatData())
                .setAmmoInBarrel(true)
                .putAllVirtualAttachment(DefaultGunAttachments.defaults(gunId))
                .build();
    }
}
