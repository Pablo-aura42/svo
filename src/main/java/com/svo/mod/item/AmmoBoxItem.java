package com.svo.mod.item;

import net.minecraft.world.item.Item;

/**
 * Коробка патронов: ПКМ по своему солдату пополняет его запас патронов
 * (см. {@link com.svo.mod.entity.RTSSoldierEntity#mobInteract}).
 */
public class AmmoBoxItem extends Item {
    /** Сколько патронов добавляет одна коробка. */
    public static final int AMMO_PER_BOX = 60;

    public AmmoBoxItem(Properties properties) {
        super(properties);
    }
}
