package com.antiwither;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Faro de almas. Funciona con piramide como el faro normal (bloques de hierro/oro/esmeralda/diamante/netherite),
 * pero da efectos de combate fijos segun el nivel de la piramide:
 *  1: Fuerza I   2: + Resistencia I   3: Fuerza II + Absorcion   4: + Regeneracion y Resistencia II
 */
public class SoulBeaconBlock extends Block {
    public SoulBeaconBlock(Properties properties) { super(properties); }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        level.scheduleTick(pos, this, 40);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int lvl = pyramidLevel(level, pos);
        if (lvl > 0) {
            double range = lvl * 10 + 10;
            AABB box = new AABB(pos).inflate(range, 0, range).expandTowards(0, level.getHeight(), 0);
            for (Player p : level.getEntitiesOfClass(Player.class, box)) {
                give(p, new MobEffectInstance(MobEffects.DAMAGE_BOOST, 260, lvl >= 3 ? 1 : 0, true, true));
                if (lvl >= 2) give(p, new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 260, lvl >= 4 ? 1 : 0, true, true));
                if (lvl >= 3) give(p, new MobEffectInstance(MobEffects.ABSORPTION, 260, 0, true, true));
                if (lvl >= 4) give(p, new MobEffectInstance(MobEffects.REGENERATION, 260, 0, true, true));
            }
        }
        level.scheduleTick(pos, this, 80);
    }

    private static void give(Player p, MobEffectInstance e) { p.addEffect(e); }

    private static int pyramidLevel(Level level, BlockPos pos) {
        int lvl = 0;
        for (int i = 1; i <= 4; i++) {
            int y = pos.getY() - i;
            if (y < level.getMinBuildHeight()) break;
            boolean ok = true;
            for (int x = pos.getX() - i; x <= pos.getX() + i && ok; x++) {
                for (int z = pos.getZ() - i; z <= pos.getZ() + i; z++) {
                    if (!level.getBlockState(new BlockPos(x, y, z)).is(BlockTags.BEACON_BASE_BLOCKS)) { ok = false; break; }
                }
            }
            if (!ok) break;
            lvl = i;
        }
        return lvl;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(2) == 0) {
            level.addParticle(AntiWitherMod.BLUE_FLAME, pos.getX() + 0.5 + random.nextGaussian() * 0.2, pos.getY() + 1.0,
                    pos.getZ() + 0.5 + random.nextGaussian() * 0.2, 0, 0.12, 0);
        }
        if (random.nextInt(4) == 0) {
            double a = random.nextDouble() * Math.PI * 2;
            level.addParticle(AntiWitherMod.ENERGY_ORB, pos.getX() + 0.5 + Math.cos(a) * 0.9, pos.getY() + 0.4 + random.nextDouble(),
                    pos.getZ() + 0.5 + Math.sin(a) * 0.9, 0, 0.05, 0);
        }
    }
}
