package com.svo.mod.entity;

import com.svo.mod.SvoMod;
import com.svo.mod.compat.TaczCompat;
import com.svo.mod.entity.ai.AttackTargetGoal;
import com.svo.mod.entity.ai.MoveToClickGoal;
import com.svo.mod.item.AmmoBoxItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Objects;
import java.util.UUID;

/**
 * Базовый юнит RTS. Передвигается по приказу игрока (см. {@link MoveToClickGoal}),
 * хранит текущее оружие TACZ (в основной руке) и запас патронов.
 */
public class RTSSoldierEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> DATA_RESERVE_AMMO =
            SynchedEntityData.defineId(RTSSoldierEntity.class, EntityDataSerializers.INT);
    /** Синхронизируемые на клиент состояния анимаций (идут через стандартный SynchedEntityData). */
    private static final EntityDataAccessor<Boolean> DATA_AIMING =
            SynchedEntityData.defineId(RTSSoldierEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RELOADING =
            SynchedEntityData.defineId(RTSSoldierEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_LAST_SHOT_TIME =
            SynchedEntityData.defineId(RTSSoldierEntity.class, EntityDataSerializers.INT);
    /** Синхронизируемые на клиент id ствола и патроны в магазине. */
    private static final EntityDataAccessor<String> DATA_GUN_ID =
            SynchedEntityData.defineId(RTSSoldierEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_MAGAZINE_AMMO =
            SynchedEntityData.defineId(RTSSoldierEntity.class, EntityDataSerializers.INT);
    private static final String TAG_OWNER = "SvoOwner";
    private static final String TAG_GUN_ID = "SvoGunId";
    private static final String TAG_RESERVE_AMMO = "SvoReserveAmmo";
    private static final String TAG_MAGAZINE_AMMO = "SvoMagazineAmmo";
    private static final String TAG_MOVE_TARGET = "SvoMoveTarget";
    private static final String TAG_ATTACK_TARGET = "SvoAttackTarget";
    private static final String TAG_ATTACK_MODE = "SvoAttackMode";
    private static final String TAG_ATTACK_STANDOFF = "SvoAttackStandoff";
    /** Сколько тиков ждём загрузки сущности-цели по UUID после чтения NBT. */
    private static final int PENDING_TARGET_TIMEOUT_TICKS = 200;
    /** Страховочный таймаут анимации перезарядки, если TACZ так и не начал перезарядку. */
    private static final int RELOAD_ANIM_TIMEOUT_TICKS = 200;
    /** Максимальный поворот солдата к точке прицеливания за тик, градусы. */
    private static final float AIM_TURN_SPEED = 20.0F;
    /** Допустимое отклонение от расчётной точки прицеливания перед выстрелом, градусы. */
    private static final double FIRE_ANGLE_TOLERANCE = 2.0D;
    /** Смещение точки вылета пули TACZ ниже глаз (см. EntityKineticBullet). */
    private static final double MUZZLE_EYE_DROP = 0.1D;

    @Nullable
    private UUID owner;
    @Nullable
    private Vec3 moveTarget;
    @Nullable
    private Entity attackTarget;
    @Nullable
    private AttackMode attackMode;
    private double attackStandoffDistance;
    @Nullable
    private ResourceLocation gunId;
    private boolean weaponInitialized;
    /** Идёт ли сейчас прицеливание/стрельба по текущей цели (только сервер). */
    private boolean rangedCombatActive;
    /** Серверное отслеживание фактического старта/окончания перезарядки TACZ. */
    private boolean reloadAnimSeenActive;
    private int reloadAnimTicks;
    /** Цель из NBT, которую ещё не удалось найти в мире (ждём загрузки чанка). */
    @Nullable
    private UUID pendingAttackTarget;
    private int pendingAttackTargetTicks;
    /** Поворот корпуса/наклона к цели, применяется после super.tick() (после LookControl). */
    private boolean aimRotationPending;
    private float pendingAimYaw;
    private float pendingAimPitch;

    public RTSSoldierEntity(EntityType<? extends PathfinderMob> entityType, Level level) {
        super(entityType, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_RESERVE_AMMO, 0);
        this.entityData.define(DATA_AIMING, false);
        this.entityData.define(DATA_RELOADING, false);
        this.entityData.define(DATA_LAST_SHOT_TIME, -1000);
        this.entityData.define(DATA_GUN_ID, "");
        this.entityData.define(DATA_MAGAZINE_AMMO, 0);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.FOLLOW_RANGE, 48.0D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.ARMOR, 2.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new AttackTargetGoal(this));
        this.goalSelector.addGoal(1, new MoveToClickGoal(this));
    }

    @Override
    public boolean requiresCustomPersistence() {
        return true;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        this.applyPendingAimRotation();
        // Для /summon и прочих способов спавна без жетона: выдать оружие по умолчанию.
        if (!this.weaponInitialized) {
            this.weaponInitialized = true;
            if (this.getMainHandItem().isEmpty() && TaczCompat.isLoaded()) {
                this.equipDefaultGun();
            }
        }
        this.syncReserveAmmoWithGun();
        this.syncSyncedGunState();
        this.tickPendingAttackTarget();
        this.tickReloadAnimation();
    }

    /** Обновляет синхронизируемые на клиент id ствола и число патронов в магазине (только сервер). */
    private void syncSyncedGunState() {
        ResourceLocation currentGunId = this.getGunId();
        String gunIdString = currentGunId == null ? "" : currentGunId.toString();
        if (!gunIdString.equals(this.entityData.get(DATA_GUN_ID))) {
            this.entityData.set(DATA_GUN_ID, gunIdString);
        }
        int magazine = TaczCompat.isLoaded() ? TaczCompat.getCurrentAmmo(this.getMainHandItem()) : 0;
        if (magazine != this.entityData.get(DATA_MAGAZINE_AMMO)) {
            this.entityData.set(DATA_MAGAZINE_AMMO, magazine);
        }
    }

    /** Пытается восстановить цель атаки из NBT, когда её сущность уже загружена в мир. */
    private void tickPendingAttackTarget() {
        if (this.pendingAttackTarget == null) {
            return;
        }
        if (this.attackTarget != null) {
            this.pendingAttackTarget = null;
            return;
        }
        if (this.level() instanceof ServerLevel serverLevel) {
            Entity resolved = serverLevel.getEntity(this.pendingAttackTarget);
            if (resolved != null) {
                this.pendingAttackTarget = null;
                if (resolved.isAlive() && !resolved.isRemoved() && !this.isFriendlyTo(resolved)) {
                    this.commandAttack(resolved, this.attackMode, this.attackStandoffDistance);
                }
                return;
            }
        }
        if (++this.pendingAttackTargetTicks > PENDING_TARGET_TIMEOUT_TICKS) {
            this.pendingAttackTarget = null;
        }
    }

    /**
     * Снимает синхронизируемую анимацию перезарядки, когда TACZ реально завершил перезарядку
     * (или по страховочному таймауту).
     */
    private void tickReloadAnimation() {
        if (!this.isReloadingAnimation()) {
            return;
        }
        if (++this.reloadAnimTicks > RELOAD_ANIM_TIMEOUT_TICKS) {
            this.stopReloadAnimation();
            return;
        }
        if (TaczCompat.isReloading(this)) {
            this.reloadAnimSeenActive = true;
        } else if (this.reloadAnimSeenActive) {
            this.stopReloadAnimation();
        }
    }

    private void startReloadAnimation() {
        this.reloadAnimSeenActive = false;
        this.reloadAnimTicks = 0;
        this.entityData.set(DATA_RELOADING, true);
    }

    private void stopReloadAnimation() {
        this.reloadAnimSeenActive = false;
        this.reloadAnimTicks = 0;
        if (this.entityData.get(DATA_RELOADING)) {
            this.entityData.set(DATA_RELOADING, false);
        }
    }

    /**
     * Запас патронов солдата хранится в NBT ствола TACZ (DummyAmmo), чтобы TACZ мог
     * перезаряжать ствол не-игроку. Здесь переносим изменения из ствола в синхронизируемое поле.
     */
    private void syncReserveAmmoWithGun() {
        if (!TaczCompat.isLoaded()) {
            return;
        }
        ItemStack gunStack = this.getMainHandItem();
        if (TaczCompat.getGunId(gunStack) == null) {
            return;
        }
        if (!TaczCompat.hasDummyAmmo(gunStack)) {
            TaczCompat.setDummyAmmo(gunStack, this.getReserveAmmo());
            return;
        }
        int dummyAmmo = TaczCompat.getDummyAmmo(gunStack);
        if (dummyAmmo != this.getReserveAmmo()) {
            this.setReserveAmmo(dummyAmmo);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && !this.isDeadOrDying()) {
            this.reactToDamage(source);
        }
        return damaged;
    }

    /** Реакция на получение урона: если солдат свободен, контратакует нападавшего. */
    private void reactToDamage(DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker == null) {
            attacker = source.getDirectEntity();
        }
        if (!(attacker instanceof LivingEntity living) || this.isFriendlyTo(living)) {
            return;
        }
        if (living instanceof Player player && (player.isSpectator() || player.isCreative())) {
            return;
        }
        if (!this.canAttack(living)) {
            return;
        }
        // Приказ на другую живую цель не перебиваем; иначе — контратака.
        if (this.attackTarget != null && this.attackTarget.isAlive() && this.attackTarget != living) {
            return;
        }
        if (this.attackTarget == living) {
            return;
        }
        this.commandAttack(living);
    }

    /**
     * Свои ли это: сам солдат, солдат того же владельца или его владелец-игрок.
     * Используется для запрета дружественного огня (см. {@code FriendlyFireEvents}).
     */
    public boolean isFriendlyTo(Entity other) {
        if (other == this) {
            return true;
        }
        if (other instanceof RTSSoldierEntity otherSoldier) {
            return Objects.equals(this.owner, otherSoldier.owner);
        }
        if (other instanceof Player player) {
            return this.isOwnedBy(player);
        }
        return false;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.isOwnedBy(player)) {
            return super.mobInteract(player, hand);
        }
        ItemStack heldStack = player.getItemInHand(hand);
        // ПКМ коробкой патронов по солдату — пополнить запас патронов.
        if (heldStack.getItem() instanceof AmmoBoxItem) {
            if (!this.hasRangedWeapon()) {
                return super.mobInteract(player, hand);
            }
            if (!this.level().isClientSide) {
                this.addAmmo(AmmoBoxItem.AMMO_PER_BOX);
                if (!player.getAbilities().instabuild) {
                    heldStack.shrink(1);
                }
                this.level().playSound(null, this.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON,
                        SoundSource.NEUTRAL, 0.8F, 1.2F);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        ResourceLocation heldGunId = TaczCompat.getGunId(heldStack);
        if (heldGunId == null) {
            return super.mobInteract(player, hand);
        }
        // ПКМ стволом TACZ по солдату — выдать ему такой же ствол.
        if (!this.level().isClientSide) {
            this.equipGun(heldGunId);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.owner != null) {
            tag.putUUID(TAG_OWNER, this.owner);
        }
        ResourceLocation currentGunId = this.getGunId();
        if (currentGunId != null) {
            tag.putString(TAG_GUN_ID, currentGunId.toString());
        }
        tag.putInt(TAG_RESERVE_AMMO, this.getReserveAmmo());
        tag.putInt(TAG_MAGAZINE_AMMO, this.getCurrentMagazineAmmo());
        if (this.moveTarget != null) {
            ListTag moveList = new ListTag();
            moveList.add(DoubleTag.valueOf(this.moveTarget.x));
            moveList.add(DoubleTag.valueOf(this.moveTarget.y));
            moveList.add(DoubleTag.valueOf(this.moveTarget.z));
            tag.put(TAG_MOVE_TARGET, moveList);
        }
        if (this.attackTarget != null) {
            tag.putUUID(TAG_ATTACK_TARGET, this.attackTarget.getUUID());
        }
        if (this.attackMode != null) {
            tag.putByte(TAG_ATTACK_MODE, (byte) this.attackMode.ordinal());
        }
        if (this.attackStandoffDistance > 0.0D) {
            tag.putDouble(TAG_ATTACK_STANDOFF, this.attackStandoffDistance);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.owner = tag.hasUUID(TAG_OWNER) ? tag.getUUID(TAG_OWNER) : null;
        this.gunId = tag.contains(TAG_GUN_ID, Tag.TAG_STRING)
                ? ResourceLocation.tryParse(tag.getString(TAG_GUN_ID))
                : null;
        this.setReserveAmmo(tag.getInt(TAG_RESERVE_AMMO));
        int savedMagazine = tag.getInt(TAG_MAGAZINE_AMMO);
        if (this.gunId != null && TaczCompat.isLoaded()
                && TaczCompat.getGunId(this.getMainHandItem()) == null) {
            ItemStack gunStack = TaczCompat.createGun(this.gunId, savedMagazine);
            if (!gunStack.isEmpty()) {
                this.setItemSlot(EquipmentSlot.MAINHAND, gunStack);
            }
        }
        ItemStack mainHand = this.getMainHandItem();
        if (TaczCompat.isLoaded() && TaczCompat.getGunId(mainHand) != null) {
            TaczCompat.setDummyAmmo(mainHand, this.getReserveAmmo());
        }
        this.moveTarget = null;
        if (tag.contains(TAG_MOVE_TARGET, Tag.TAG_LIST)) {
            ListTag moveList = tag.getList(TAG_MOVE_TARGET, Tag.TAG_DOUBLE);
            if (moveList.size() == 3) {
                this.moveTarget = new Vec3(moveList.getDouble(0), moveList.getDouble(1), moveList.getDouble(2));
            }
        }
        this.attackTarget = null;
        this.pendingAttackTarget = tag.hasUUID(TAG_ATTACK_TARGET) ? tag.getUUID(TAG_ATTACK_TARGET) : null;
        this.pendingAttackTargetTicks = 0;
        this.attackMode = tag.contains(TAG_ATTACK_MODE, Tag.TAG_BYTE)
                ? AttackMode.byOrdinal(tag.getByte(TAG_ATTACK_MODE))
                : null;
        this.attackStandoffDistance = tag.contains(TAG_ATTACK_STANDOFF, Tag.TAG_DOUBLE)
                ? Math.max(0.0D, tag.getDouble(TAG_ATTACK_STANDOFF))
                : 0.0D;
        // Боевые/анимационные состояния после загрузки сбрасываются до следующего приказа.
        this.rangedCombatActive = false;
        this.reloadAnimSeenActive = false;
        this.reloadAnimTicks = 0;
        this.setAiming(false);
        this.stopReloadAnimation();
        this.syncSyncedGunState();
    }

    @Nullable
    public ResourceLocation getGunId() {
        if (this.gunId != null) {
            return this.gunId;
        }
        ResourceLocation handGunId = TaczCompat.getGunId(this.getMainHandItem());
        if (handGunId != null) {
            this.gunId = handGunId;
            return handGunId;
        }
        String syncedGunId = this.entityData.get(DATA_GUN_ID);
        return syncedGunId.isEmpty() ? null : ResourceLocation.tryParse(syncedGunId);
    }

    public int getReserveAmmo() {
        return this.entityData.get(DATA_RESERVE_AMMO);
    }

    public void setReserveAmmo(int amount) {
        this.entityData.set(DATA_RESERVE_AMMO, Math.max(0, amount));
    }

    public void addReserveAmmo(int amount) {
        if (amount != 0) {
            this.setReserveAmmo(this.getReserveAmmo() + amount);
            ItemStack gunStack = this.getMainHandItem();
            if (TaczCompat.isLoaded() && TaczCompat.getGunId(gunStack) != null) {
                TaczCompat.setDummyAmmo(gunStack, this.getReserveAmmo());
            }
        }
    }

    /** Пополняет запас патронов (только сервер). Возвращает, сколько патронов добавлено. */
    public int addAmmo(int rounds) {
        if (this.level().isClientSide || rounds <= 0) {
            return 0;
        }
        this.addReserveAmmo(rounds);
        return rounds;
    }

    public int getCurrentMagazineAmmo() {
        if (this.level() != null && this.level().isClientSide) {
            return this.entityData.get(DATA_MAGAZINE_AMMO);
        }
        return TaczCompat.getCurrentAmmo(this.getMainHandItem());
    }

    /** Есть ли в основной руке ствол TACZ с известной дальностью. */
    public boolean hasRangedWeapon() {
        if (!TaczCompat.isLoaded()) {
            return false;
        }
        ResourceLocation handGunId = TaczCompat.getGunId(this.getMainHandItem());
        return handGunId != null && TaczCompat.getEffectiveRange(handGunId) > 0.0D;
    }

    /** Есть ли чем стрелять: патроны в магазине или в запасе. */
    public boolean hasAnyAmmo() {
        return this.getCurrentMagazineAmmo() > 0 || this.getReserveAmmo() > 0;
    }

    /**
     * Итоговый тип атаки: без ствола или без патронов — ближний бой.
     * Пустой магазин при непустом запасе остаётся огнестрелом (солдат перезарядится).
     */
    public AttackMode resolveAttackMode() {
        if (this.attackMode == AttackMode.MELEE) {
            return AttackMode.MELEE;
        }
        return this.hasRangedWeapon() && this.hasAnyAmmo() ? AttackMode.RANGED : AttackMode.MELEE;
    }

    /** Дистанция, к которой солдат стремится при стрельбе (или 0 — авто по стволу). */
    public double getAttackStandoffDistance() {
        return this.attackStandoffDistance;
    }

    /** Дистанция стрельбы: заданная приказом или дальность текущего ствола. */
    public double getAttackRange() {
        if (this.attackStandoffDistance > 0.0D) {
            return this.attackStandoffDistance;
        }
        ResourceLocation handGunId = TaczCompat.getGunId(this.getMainHandItem());
        double range = TaczCompat.getEffectiveRange(handGunId);
        return range > 0.0D ? range : 2.0D;
    }

    /** Стойка прицеливания/стрельбы (синхронизируется на клиент для анимации). */
    public boolean isAiming() {
        return this.entityData.get(DATA_AIMING);
    }

    public void setAiming(boolean aiming) {
        this.entityData.set(DATA_AIMING, aiming);
    }

    /** Активна ли сейчас анимация перезарядки на клиенте. */
    public boolean isReloadingAnimation() {
        return this.entityData.get(DATA_RELOADING);
    }

    /** Время последнего успешного выстрела (тики gameTime, int с переполнением). */
    public int getLastShotTime() {
        return this.entityData.get(DATA_LAST_SHOT_TIME);
    }

    /** Сколько тиков прошло с последнего выстрела; большое число, если выстрела ещё не было. */
    public int getTicksSinceLastShot() {
        if (this.level() == null) {
            return Integer.MAX_VALUE;
        }
        int elapsed = (int) this.level().getGameTime() - this.getLastShotTime();
        return elapsed >= 0 ? elapsed : Integer.MAX_VALUE;
    }

    /** Сбрасывает состояние прицеливания/перезарядки TACZ при выходе из огневого боя. */
    public void stopRangedCombat() {
        this.setAiming(false);
        this.aimRotationPending = false;
        this.stopReloadAnimation();
        if (!this.rangedCombatActive) {
            return;
        }
        this.rangedCombatActive = false;
        if (!this.level().isClientSide && TaczCompat.isLoaded()) {
            TaczCompat.aim(this, false);
            if (TaczCompat.isReloading(this)) {
                TaczCompat.cancelReload(this);
            }
        }
    }

    /** Выдает оружие по умолчанию (M4A1), если TACZ установлен. */
    public boolean equipDefaultGun() {
        return this.equipGun(TaczCompat.DEFAULT_GUN);
    }

    /** Выдает солдату ствол TACZ по id (полный магазин + запас патронов). Только на сервере. */
    public boolean equipGun(@Nullable ResourceLocation newGunId) {
        if (this.level().isClientSide || !TaczCompat.isLoaded()) {
            return false;
        }
        if (!TaczCompat.isGunAvailable(newGunId)) {
            return false;
        }
        ItemStack gunStack = TaczCompat.createGun(newGunId, -1);
        if (gunStack.isEmpty()) {
            return false;
        }
        this.stopRangedCombat();
        this.gunId = newGunId;
        this.entityData.set(DATA_GUN_ID, newGunId.toString());
        this.setItemSlot(EquipmentSlot.MAINHAND, gunStack);
        int reserve = TaczCompat.getMagazineSize(newGunId) * TaczCompat.DEFAULT_RESERVE_MAGAZINES;
        this.setReserveAmmo(reserve);
        TaczCompat.setDummyAmmo(gunStack, reserve);
        this.syncSyncedGunState();
        return true;
    }

    /** Переключает солдата на следующий доступный ствол из списка. */
    public boolean cycleGun() {
        return this.equipGun(TaczCompat.nextAllowedGun(this.getGunId()));
    }

    public void setOwner(@Nullable Player player) {
        this.owner = player == null ? null : player.getUUID();
    }

    /** Юнит без владельца (например, /summon) слушается любого игрока. */
    public boolean isOwnedBy(Player player) {
        return this.owner == null || this.owner.equals(player.getUUID());
    }

    public void commandMoveTo(Vec3 target) {
        this.moveTarget = target;
        this.attackTarget = null;
        this.stopRangedCombat();
    }

    @Nullable
    public Vec3 getMoveTarget() {
        return this.moveTarget;
    }

    public void clearMoveTarget() {
        this.moveTarget = null;
    }

    public void commandAttack(Entity target) {
        this.commandAttack(target, AttackMode.AUTO, 0.0D);
    }

    public void commandAttack(Entity target, @Nullable AttackMode mode, double standoffDistance) {
        if (this.isFriendlyTo(target)) {
            return;
        }
        this.stopRangedCombat();
        this.attackTarget = target;
        this.attackMode = mode == null ? AttackMode.AUTO : mode;
        this.attackStandoffDistance = Double.isFinite(standoffDistance) && standoffDistance > 0.0D
                ? Math.min(standoffDistance, 128.0D)
                : 0.0D;
        this.moveTarget = null;
        this.setAiming(false);
    }

    @Nullable
    public Entity getAttackTargetEntity() {
        return this.attackTarget;
    }

    @Nullable
    public AttackMode getAttackMode() {
        return this.attackMode;
    }

    public void clearAttackTarget() {
        this.stopRangedCombat();
        this.attackTarget = null;
        this.attackMode = null;
        this.attackStandoffDistance = 0.0D;
        this.setAiming(false);
    }

    /**
     * Один тик огневого боя: прицеливание с учётом баллистики TACZ, выстрел с кулдауном TACZ,
     * перезарядка при пустом магазине и bolt-цикл для ручной затворной винтовки.
     * Вызывать только на сервере, когда цель в зоне огня и есть линия видимости.
     */
    public void tickRangedAttack(Entity target) {
        if (this.level().isClientSide || !TaczCompat.isLoaded() || !this.hasRangedWeapon()) {
            return;
        }
        if (!this.rangedCombatActive) {
            this.rangedCombatActive = true;
            TaczCompat.drawGun(this);
        }
        this.setAiming(true);
        TaczCompat.aim(this, true);

        // Ось Y (yaw по dx/dz — участвует ось Z) и ось X (pitch с компенсацией падения пули)
        // доводим сами: LookControl поворачивает только голову (yHeadRot), а getLookAngle()
        // у сущности берёт yRot корпуса, и к тому же LookControl перезаписывает XRot без баллистики.
        float desiredYaw = this.computeAimYaw(target);
        float desiredPitch = this.computeAimPitch(target);
        this.queueAimRotation(desiredYaw, desiredPitch);

        if (Math.abs(Mth.wrapDegrees(desiredYaw - this.getYRot())) > FIRE_ANGLE_TOLERANCE
                || Math.abs(Mth.wrapDegrees(desiredPitch - this.getXRot())) > FIRE_ANGLE_TOLERANCE) {
            return;
        }
        // Ждём завершения доставания ствола и прицеливания (точность TACZ для AIM-режима).
        if (TaczCompat.getAimingProgress(this) < 0.999F) {
            return;
        }
        if (TaczCompat.isReloading(this) || TaczCompat.isBolting(this)) {
            return;
        }

        // pitch/yaw не передаются — TACZ берёт направление из текущего
        // поворота солдата (yRot корпуса и XRot наклона, выставленных нами).
        TaczCompat.ShootOutcome outcome = TaczCompat.shoot(this, null, null);
        switch (outcome) {
            case SUCCESS -> {
                this.entityData.set(DATA_LAST_SHOT_TIME, (int) this.level().getGameTime());
                TaczCompat.playShootSound(this);
                this.spawnMuzzleFlash();
            }
            case NO_AMMO -> {
                if (this.getReserveAmmo() > 0) {
                    if (!this.isReloadingAnimation()) {
                        this.startReloadAnimation();
                        TaczCompat.playReloadSound(this);
                    }
                    TaczCompat.reload(this);
                } else {
                    // Патронов нет ни в магазине, ни в запасе — выходим из огневого боя.
                    this.stopRangedCombat();
                }
            }
            case NEED_BOLT -> {
                TaczCompat.bolt(this);
                TaczCompat.playBoltSound(this);
            }
            case NOT_DRAW -> TaczCompat.drawGun(this);
            default -> {
                // COOL_DOWN / IS_DRAWING / IS_RELOADING / IS_BOLTING — ждём следующий тик.
            }
        }
    }

    /** Вспышка у дульного среза при успешном выстреле (частицы видны всем рядом). */
    private void spawnMuzzleFlash() {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Vec3 muzzle = this.getEyePosition()
                .add(this.getLookAngle().scale(1.2D))
                .add(0.0D, -MUZZLE_EYE_DROP, 0.0D);
        serverLevel.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z,
                2, 0.02D, 0.02D, 0.02D, 0.01D);
        serverLevel.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z,
                2, 0.03D, 0.03D, 0.03D, 0.005D);
    }

    /** Yaw на цель по dx/dz (ось Z учитывается через atan2). */
    private float computeAimYaw(Entity target) {
        Vec3 aimPoint = target.getBoundingBox().getCenter();
        double dx = aimPoint.x - this.getX();
        double dz = aimPoint.z - this.getZ();
        return (float) (Mth.atan2(dz, dx) * (180.0D / Math.PI)) - 90.0F;
    }

    /** Планирует доворот корпуса и наклона к цели не быстрее 20 градусов/тик. */
    private void queueAimRotation(float desiredYaw, float desiredPitch) {
        float yawDelta = Mth.clamp(Mth.wrapDegrees(desiredYaw - this.getYRot()), -AIM_TURN_SPEED, AIM_TURN_SPEED);
        float pitchDelta = Mth.clamp(Mth.wrapDegrees(desiredPitch - this.getXRot()), -AIM_TURN_SPEED, AIM_TURN_SPEED);
        this.pendingAimYaw = this.getYRot() + yawDelta;
        this.pendingAimPitch = Mth.clamp(this.getXRot() + pitchDelta, -90.0F, 90.0F);
        this.aimRotationPending = true;
    }

    /** Применяет запланированный поворот после super.tick(), чтобы LookControl его не перезаписал. */
    private void applyPendingAimRotation() {
        if (!this.aimRotationPending) {
            return;
        }
        this.aimRotationPending = false;
        this.setYRot(this.pendingAimYaw);
        this.setXRot(this.pendingAimPitch);
        this.setYBodyRot(this.pendingAimYaw);
        this.setYHeadRot(this.pendingAimYaw);
    }

    /**
     * Вычисляет pitch в конвенции Minecraft (положительный — вниз, отрицательный — вверх)
     * для попадания в центр цели с учётом баллистики TACZ: старт от точки выстрела
     * (глаз минус 0.1), пуля летит distance / v тиков, гравитация g отнимает g * t^2 / 2
     * по y, цель движется — ведём её на время полёта. Угол возвышения считаем вверх
     * положительным, затем инвертируем под сигнатуру getXRot().
     */
    private float computeAimPitch(Entity target) {
        Vec3 from = new Vec3(this.getX(), this.getEyeY() - MUZZLE_EYE_DROP, this.getZ());
        Vec3 aimPoint = target.getBoundingBox().getCenter();
        double dx = aimPoint.x - from.x;
        double dz = aimPoint.z - from.z;
        double dy = aimPoint.y - from.y;
        TaczCompat.Ballistics ballistics = TaczCompat.getBallistics(this.getGunId());
        double horizontal = Math.hypot(dx, dz);
        if (ballistics == null || !(ballistics.speed() > 0.0F) || horizontal < 1.0E-4D) {
            float elevation = (float) Math.toDegrees(Math.atan2(dy, Math.max(horizontal, 1.0E-4D)));
            return Mth.clamp(-elevation, -90.0F, 90.0F);
        }
        double v = ballistics.speedPerTick();
        double distance = horizontal;
        double t = distance / v;
        // Упреждение: ведём цель на время полёта пули.
        double leadY = target.getDeltaMovement().y * t;
        double climb = (dy + leadY + 0.5D * ballistics.gravity() * t * t) / (v * t);
        climb = Math.max(-1.0D, Math.min(1.0D, climb));
        float elevation = (float) Math.toDegrees(Math.asin(climb));
        return Mth.clamp(-elevation, -90.0F, 90.0F);
    }
}
