package com.svo.mod.client.model;

import com.svo.mod.entity.RTSSoldierEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/**
 * Модель солдата с процедурными анимациями: стойка прицеливания, отдача от выстрела
 * и перезарядка. Состояния приходят с сервера через SynchedEntityData.
 */
public class RTSSoldierModel extends PlayerModel<RTSSoldierEntity> {
    /** Длительность отдачи от выстрела в тиках. */
    public static final int RECOIL_TICKS = 4;
    /** Наклон рук вперёд в стойке прицеливания (радианы). */
    private static final float AIM_PITCH = -1.35F;

    public RTSSoldierModel(ModelPart root) {
        super(root, false);
    }

    @Override
    public void setupAnim(RTSSoldierEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        if (entity.isAiming()) {
            this.applyAimPose(computeRecoil(entity));
        }
        if (entity.isReloadingAnimation()) {
            this.applyReloadPose(ageInTicks);
        }
    }

    private static float computeRecoil(RTSSoldierEntity entity) {
        int elapsed = entity.getTicksSinceLastShot();
        if (elapsed < 0 || elapsed >= RECOIL_TICKS) {
            return 0.0F;
        }
        return 1.0F - (float) elapsed / (float) RECOIL_TICKS;
    }

    /** Стойка удержания ствола двумя руками; recoil 1 → 0 подбрасывает руки вверх. */
    private void applyAimPose(float recoil) {
        this.rightArm.xRot = AIM_PITCH - recoil * 0.18F;
        this.rightArm.yRot = 0.15F;
        this.rightArm.zRot = 0.05F;

        this.leftArm.xRot = -1.25F - recoil * 0.12F;
        this.leftArm.yRot = -0.55F;
        this.leftArm.zRot = -0.20F;

        this.body.xRot = -0.05F * recoil;
    }

    /** Перезарядка: правая рука опускает ствол, левая тянется к магазину. */
    private void applyReloadPose(float ageInTicks) {
        float cycle = Mth.sin(ageInTicks * 0.5F);

        this.rightArm.xRot = -0.95F + cycle * 0.12F;
        this.rightArm.yRot = 0.15F;
        this.rightArm.zRot = 0.05F;

        this.leftArm.xRot = -0.45F + cycle * 0.35F;
        this.leftArm.yRot = -0.25F;
        this.leftArm.zRot = -0.35F;

        this.body.xRot = 0.10F;
        this.head.xRot = 0.25F;
    }
}
