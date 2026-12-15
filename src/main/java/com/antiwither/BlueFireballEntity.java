package com.antiwither;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.HitResult;

public class BlueFireballEntity extends Fireball {

    public BlueFireballEntity(EntityType<? extends BlueFireballEntity> type, Level level) {
        super(type, level);
        this.setItem(new ItemStack(AntiWitherMod.BLUE_FIREBALL_ITEM));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 0, 0, 0);
        }
        if (!level().isClientSide && tickCount > 200) discard();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level().isClientSide) return;
        ServerLevel sl = (ServerLevel) level();

        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.0),
                en -> !(en instanceof AntiWitherEntity))) {
            e.hurt(damageSources().indirectMagic(this, getOwner()), 10.0F);
            e.igniteForSeconds(6);
        }
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 40, 1.0, 1.0, 1.0, 0.05);
        sl.sendParticles(ParticleTypes.EXPLOSION, getX(), getY(), getZ(), 1, 0, 0, 0, 0);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 1.3F);
        igniteArea(sl, blockPosition(), 2);
        discard();
    }

    /** Pone fuego alrededor de un punto (respeta la regla mobGriefing). */
    public static void igniteArea(Level level, BlockPos c, int r) {
        if (!(level instanceof ServerLevel sl) || !sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, 1, r))) {
            if (p.distSqr(c) > r * r + 1) continue;
            if (level.random.nextFloat() > 0.65F) continue;
            if (level.getBlockState(p).isAir() && BaseFireBlock.canBePlacedAt(level, p, Direction.UP)) {
                level.setBlockAndUpdate(p, BaseFireBlock.getState(level, p));
            }
        }
    }
}
