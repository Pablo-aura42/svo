package com.svo.mod.compat;

import com.svo.mod.SvoMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Мягкая интеграция с TACZ. Все обращения к классам TACZ вынесены в {@link TaczGunImpl},
 * который загружается только при наличии мода TACZ — без него SVO работает как раньше.
 */
public final class TaczCompat {
    public static final String MOD_ID = "tacz";

    /** Ствол по умолчанию для солдата. */
    public static final ResourceLocation DEFAULT_GUN = new ResourceLocation(MOD_ID, "m4a1");

    /** Доступные солдату стволы TACZ (порядок = порядок переключения). */
    public static final List<ResourceLocation> ALLOWED_GUNS = List.of(
            new ResourceLocation(MOD_ID, "m4a1"),
            new ResourceLocation(MOD_ID, "ak47"),
            new ResourceLocation(MOD_ID, "ai_awp"),
            new ResourceLocation(MOD_ID, "glock_17")
    );

    /** Сколько магазинов в запас выдается солдату при выдаче оружия. */
    public static final int DEFAULT_RESERVE_MAGAZINES = 4;

    /** Баллистика пули TACZ: скорость в блоках/с (как в данных ствола), гравитация и трение за тик. */
    public record Ballistics(float speed, float gravity, float friction) {
        public double speedPerTick() {
            return this.speed / 20.0D;
        }
    }

    /** Результат выстрела TACZ, не зависящий от классов TACZ. */
    public enum ShootOutcome {
        SUCCESS,
        COOL_DOWN,
        NO_AMMO,
        NOT_DRAW,
        NEED_BOLT,
        IS_RELOADING,
        IS_DRAWING,
        IS_BOLTING,
        OTHER
    }

    /** Кэш проверки наличия API TACZ; false, если мода нет или его API несовместимо. */
    @Nullable
    private static Boolean apiAvailable;

    private TaczCompat() {
    }

    /**
     * Доступна ли интеграция с TACZ: мод загружен и в нём присутствуют ключевые классы API.
     * При несовместимой версии TACZ интеграция отключается, а мод продолжает работать
     * в режиме без TACZ (солдаты воюют в ближнем бою).
     */
    public static boolean isLoaded() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return false;
        }
        if (apiAvailable == null) {
            apiAvailable = checkTaczApi();
        }
        return apiAvailable;
    }

    private static boolean checkTaczApi() {
        try {
            ClassLoader loader = TaczCompat.class.getClassLoader();
            for (String className : new String[]{
                    "com.tacz.guns.api.TimelessAPI",
                    "com.tacz.guns.api.entity.IGunOperator",
                    "com.tacz.guns.api.item.IGun",
                    "com.tacz.guns.api.item.builder.GunItemBuilder"
            }) {
                Class.forName(className, false, loader);
            }
            return true;
        } catch (Throwable throwable) {
            SvoMod.LOGGER.warn("SVO: TACZ is loaded but its API is incompatible, disabling TACZ integration", throwable);
            return false;
        }
    }

    @Nullable
    public static ResourceLocation getGunId(ItemStack stack) {
        if (stack.isEmpty() || !isLoaded()) {
            return null;
        }
        return TaczGunImpl.getGunId(stack);
    }

    public static boolean isGun(ItemStack stack) {
        return getGunId(stack) != null;
    }

    public static boolean isGunAvailable(@Nullable ResourceLocation gunId) {
        return gunId != null && isLoaded() && TaczGunImpl.isGunAvailable(gunId);
    }

    public static int getMagazineSize(@Nullable ResourceLocation gunId) {
        if (gunId == null || !isLoaded()) {
            return 0;
        }
        return TaczGunImpl.getMagazineSize(gunId);
    }

    public static int getCurrentAmmo(ItemStack stack) {
        if (stack.isEmpty() || !isLoaded()) {
            return 0;
        }
        return TaczGunImpl.getCurrentAmmo(stack);
    }

    /** Дальность уверенного огня для ствола (блоки); 0, если TACZ нет или ствол неизвестен. */
    public static double getEffectiveRange(@Nullable ResourceLocation gunId) {
        if (gunId == null || !isLoaded()) {
            return 0.0D;
        }
        return TaczGunImpl.getEffectiveRange(gunId);
    }

    @Nullable
    public static Ballistics getBallistics(@Nullable ResourceLocation gunId) {
        if (gunId == null || !isLoaded()) {
            return null;
        }
        return TaczGunImpl.getBallistics(gunId);
    }

    public static boolean hasDummyAmmo(ItemStack stack) {
        return !stack.isEmpty() && isLoaded() && TaczGunImpl.hasDummyAmmo(stack);
    }

    public static int getDummyAmmo(ItemStack stack) {
        if (stack.isEmpty() || !isLoaded()) {
            return 0;
        }
        return TaczGunImpl.getDummyAmmo(stack);
    }

    public static void setDummyAmmo(ItemStack stack, int amount) {
        if (stack.isEmpty() || !isLoaded()) {
            return;
        }
        TaczGunImpl.setDummyAmmo(stack, amount);
    }

    public static void drawGun(LivingEntity shooter) {
        if (isLoaded()) {
            TaczGunImpl.drawGun(shooter);
        }
    }

    public static void aim(LivingEntity shooter, boolean aiming) {
        if (isLoaded()) {
            TaczGunImpl.aim(shooter, aiming);
        }
    }

    public static void reload(LivingEntity shooter) {
        if (isLoaded()) {
            TaczGunImpl.reload(shooter);
        }
    }

    public static void cancelReload(LivingEntity shooter) {
        if (isLoaded()) {
            TaczGunImpl.cancelReload(shooter);
        }
    }

    public static void bolt(LivingEntity shooter) {
        if (isLoaded()) {
            TaczGunImpl.bolt(shooter);
        }
    }

    public static boolean isReloading(LivingEntity shooter) {
        return isLoaded() && TaczGunImpl.isReloading(shooter);
    }

    public static boolean isBolting(LivingEntity shooter) {
        return isLoaded() && TaczGunImpl.isBolting(shooter);
    }

    public static float getAimingProgress(LivingEntity shooter) {
        return isLoaded() ? TaczGunImpl.getSynAimingProgress(shooter) : 0.0F;
    }

    public static ShootOutcome shoot(LivingEntity shooter, @Nullable Float pitch, @Nullable Float yaw) {
        if (!isLoaded()) {
            return ShootOutcome.OTHER;
        }
        return TaczGunImpl.shoot(shooter, pitch, yaw);
    }

    /** Звук выстрела TACZ (shoot_3p) для всех игроков в радиусе слышимости. */
    public static void playShootSound(LivingEntity shooter) {
        if (isLoaded()) {
            TaczGunImpl.playShootSound(shooter, shooter.getMainHandItem());
        }
    }

    /** Звук перезарядки TACZ (reload_empty). */
    public static void playReloadSound(LivingEntity shooter) {
        if (isLoaded()) {
            TaczGunImpl.playReloadSound(shooter, shooter.getMainHandItem());
        }
    }

    /** Звук передёргивания затвора TACZ (bolt). */
    public static void playBoltSound(LivingEntity shooter) {
        if (isLoaded()) {
            TaczGunImpl.playBoltSound(shooter, shooter.getMainHandItem());
        }
    }

    /**
     * Создает ItemStack ствола TACZ. {@code ammoCount < 0} — полный магазин.
     * Возвращает {@link ItemStack#EMPTY}, если TACZ нет или ствол недоступен.
     */
    public static ItemStack createGun(@Nullable ResourceLocation gunId, int ammoCount) {
        if (gunId == null || !isLoaded()) {
            return ItemStack.EMPTY;
        }
        return TaczGunImpl.createGun(gunId, ammoCount);
    }

    @Nullable
    public static ResourceLocation nextAllowedGun(@Nullable ResourceLocation current) {
        if (ALLOWED_GUNS.isEmpty()) {
            return null;
        }
        if (current == null) {
            return ALLOWED_GUNS.get(0);
        }
        int index = ALLOWED_GUNS.indexOf(current);
        return ALLOWED_GUNS.get((index + 1) % ALLOWED_GUNS.size());
    }
}
