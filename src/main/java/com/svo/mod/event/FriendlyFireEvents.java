package com.svo.mod.event;

import com.svo.mod.SvoMod;
import com.svo.mod.entity.RTSSoldierEntity;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Запрет дружественного огня: пули/удары солдата не наносят урон своим
 * (самому солдату, солдатам того же владельца и владельцу-игроку).
 */
@Mod.EventBusSubscriber(modid = SvoMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class FriendlyFireEvents {
    private FriendlyFireEvents() {}

    @SubscribeEvent
    public static void onLivingAttack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide) {
            return;
        }
        Entity attacker = event.getSource().getEntity();
        if (!(attacker instanceof RTSSoldierEntity soldier)) {
            return;
        }
        if (soldier.isFriendlyTo(event.getEntity())) {
            event.setCanceled(true);
        }
    }
}
