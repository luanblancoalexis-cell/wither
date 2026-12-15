package com.antiwither;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Bloque de almas. Si se usa en el CENTRO del totem del wither (arena/tierra de almas a los lados y debajo,
 * 3 craneos de wither skeleton encima) invoca al Soul Charged Wither.
 */
public class SoulBlock extends Block {
    public SoulBlock(Properties properties) { super(properties); }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        level.scheduleTick(pos, this, 10);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!trySummon(level, pos)) level.scheduleTick(pos, this, 10);
    }

    private static boolean isSkull(BlockState s) {
        return s.is(Blocks.WITHER_SKELETON_SKULL) || s.is(Blocks.WITHER_SKELETON_WALL_SKULL);
    }

    private static boolean trySummon(ServerLevel level, BlockPos c) {
        BlockPos stem = c.below();
        if (!level.getBlockState(stem).is(BlockTags.WITHER_SUMMON_BASE_BLOCKS)) return false;
        for (Direction d : new Direction[] {Direction.EAST, Direction.SOUTH}) {
            BlockPos l = c.relative(d), r = c.relative(d.getOpposite());
            if (!level.getBlockState(l).is(BlockTags.WITHER_SUMMON_BASE_BLOCKS)) continue;
            if (!level.getBlockState(r).is(BlockTags.WITHER_SUMMON_BASE_BLOCKS)) continue;
            if (!isSkull(level.getBlockState(c.above())) || !isSkull(level.getBlockState(l.above())) || !isSkull(level.getBlockState(r.above()))) continue;

            BlockPos[] all = {c, l, r, stem, c.above(), l.above(), r.above()};
            for (BlockPos p : all) {
                level.levelEvent(2001, p, Block.getId(level.getBlockState(p)));
                level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            }
            AntiWitherEntity boss = AntiWitherMod.ANTI_WITHER.create(level);
            if (boss != null) {
                boss.moveTo(c.getX() + 0.5, c.getY() - 1.0, c.getZ() + 0.5, 0.0F, 0.0F);
                boss.setPersistenceRequired();
                level.addFreshEntity(boss);
                level.sendParticles(AntiWitherMod.VOID_SPARK, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 120, 1.5, 1.5, 1.5, 0.4);
                level.sendParticles(AntiWitherMod.BLUE_FLAME, c.getX() + 0.5, c.getY(), c.getZ() + 0.5, 80, 1.5, 1.5, 1.5, 0.2);
                level.playSound(null, c, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 5.0F, 0.8F);
            }
            return true;
        }
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(6) == 0) {
            level.addParticle(ParticleTypes.SOUL, pos.getX() + random.nextDouble(), pos.getY() + 1.0, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
        }
    }
}
