package com.svo.mod.registry;

import com.svo.mod.SvoMod;
import com.svo.mod.item.AmmoBoxItem;
import com.svo.mod.item.CommandTabletItem;
import com.svo.mod.item.SoldierSpawnerItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, SvoMod.MODID);

    public static final RegistryObject<Item> SOLDIER_SPAWNER = ITEMS.register(
            "soldier_spawner",
            () -> new SoldierSpawnerItem(new Item.Properties().stacksTo(16))
    );

    public static final RegistryObject<Item> COMMAND_TABLET = ITEMS.register(
            "command_tablet",
            () -> new CommandTabletItem(new Item.Properties().stacksTo(1))
    );

    public static final RegistryObject<Item> AMMO_BOX = ITEMS.register(
            "ammo_box",
            () -> new AmmoBoxItem(new Item.Properties().stacksTo(16))
    );

    private ModItems() {}

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
