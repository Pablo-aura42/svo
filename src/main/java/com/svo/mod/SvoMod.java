package com.svo.mod;

import com.mojang.logging.LogUtils;
import com.svo.mod.entity.RTSSoldierEntity;
import com.svo.mod.network.ModNetwork;
import com.svo.mod.registry.ModEntities;
import com.svo.mod.registry.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(SvoMod.MODID)
public class SvoMod {
    public static final String MODID = "svo";
    public static final Logger LOGGER = LogUtils.getLogger();

    public SvoMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.register(modBus);
        ModItems.register(modBus);
        modBus.addListener(this::commonSetup);
        modBus.addListener(this::onEntityAttributeCreation);
        modBus.addListener(this::addCreative);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
        LOGGER.info("SVO: common setup complete");
    }

    private void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(ModEntities.RTS_SOLDIER.get(), RTSSoldierEntity.createAttributes().build());
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) {
            event.accept(ModItems.SOLDIER_SPAWNER);
            event.accept(ModItems.COMMAND_TABLET);
            event.accept(ModItems.AMMO_BOX);
        }
    }
}
