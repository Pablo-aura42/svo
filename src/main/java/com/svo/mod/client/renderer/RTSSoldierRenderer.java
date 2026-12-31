package com.svo.mod.client.renderer;

import com.svo.mod.SvoMod;
import com.svo.mod.client.model.RTSSoldierModel;
import com.svo.mod.entity.RTSSoldierEntity;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/**
 * MVP-рендерер на основе модели игрока (Steve). Кастомные модели — этап 5.
 */
public class RTSSoldierRenderer extends HumanoidMobRenderer<RTSSoldierEntity, PlayerModel<RTSSoldierEntity>> {
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(SvoMod.MODID, "textures/entity/rts_soldier.png");

    public RTSSoldierRenderer(EntityRendererProvider.Context context) {
        super(context, new RTSSoldierModel(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(RTSSoldierEntity entity) {
        return TEXTURE;
    }
}
