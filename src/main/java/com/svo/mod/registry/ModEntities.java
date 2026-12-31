package com.svo.mod.registry;

import com.svo.mod.SvoMod;
import com.svo.mod.entity.RTSSoldierEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SvoMod.MODID);

    public static final RegistryObject<EntityType<RTSSoldierEntity>> RTS_SOLDIER = ENTITY_TYPES.register(
            "rts_soldier",
            () -> EntityType.Builder.of(RTSSoldierEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build(new ResourceLocation(SvoMod.MODID, "rts_soldier").toString())
    );

    private ModEntities() {}

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
    }
}
