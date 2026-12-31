package com.svo.mod.item;

import com.svo.mod.entity.RTSSoldierEntity;
import com.svo.mod.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public class SoldierSpawnerItem extends Item {
    public SoldierSpawnerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            BlockPos clicked = context.getClickedPos();
            BlockPos spawnPos = clicked.relative(context.getClickedFace());
            while (spawnPos.getY() < clicked.getY() + 4 && !spawnClear(level, spawnPos)) {
                spawnPos = spawnPos.above();
            }
            if (!spawnClear(level, spawnPos)) {
                return InteractionResult.FAIL;
            }
            RTSSoldierEntity soldier = ModEntities.RTS_SOLDIER.get().create(level);
            if (soldier == null) {
                return InteractionResult.FAIL;
            }
            soldier.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D,
                    player.getYRot(), 0.0F);
            soldier.setOwner(player);
            soldier.equipDefaultGun();
            if (!level.addFreshEntity(soldier)) {
                return InteractionResult.FAIL;
            }
            level.playSound(null, spawnPos, SoundEvents.ARMOR_EQUIP_LEATHER,
                    SoundSource.NEUTRAL, 0.8F, 1.0F);
            if (!player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean spawnClear(Level lvl, BlockPos p) {
        return lvl.getBlockState(p).getCollisionShape(lvl, p).isEmpty()
                && lvl.getBlockState(p.above()).getCollisionShape(lvl, p.above()).isEmpty()
                && lvl.getFluidState(p).isEmpty();
    }
}
