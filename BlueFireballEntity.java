package com.antiwither;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class BlueFireballEntity extends Fireball {
    private LivingEntity homing;

    public BlueFireballEntity(EntityType<? extends BlueFireballEntity> type, Level level) {
        super(type, level);
        this.setItem(new ItemStack(AntiWitherMod.BLUE_FIREBALL_ITEM));
    }

    public void setHoming(LivingEntity target) { this.homing = target; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (int i = 0; i < 2; i++) {
                level().addParticle(AntiWitherMod.BLUE_FLAME,
                        getX() + random.nextGaussian() * 0.15, getY() + 0.2 + random.nextGaussian() * 0.15, getZ() + random.nextGaussian() * 0.15,
                        random.nextGaussian() * 0.02, 0.02, random.nextGaussian() * 0.02);
            }
            level().addParticle(AntiWitherMod.ENERGY_ORB, getX(), getY() + 0.2, getZ(), 0, 0, 0);
            return;
        }
        // Teledirigida: gira suave hacia el objetivo
        if (homing != null && homing.isAlive() && tickCount < 100) {
            Vec3 d = getDeltaMovement();
            double sp = Math.min(d.length(), 1.7);
            if (sp > 0.01) {
                Vec3 want = homing.getEyePosition().subtract(position()).normalize();
                setDeltaMovement(d.normalize().lerp(want, homing instanceof Player ? 0.04 : 0.08).normalize().scale(sp));
                hasImpulse = true;
            }
        }
        if (tickCount > 200) discard();
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level().isClientSide) return;
        ServerLevel sl = (ServerLevel) level();

        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.5),
                en -> !(en instanceof AntiWitherEntity))) {
            if (e instanceof Player) { // jugadores: dano reducido y la armadura SI cuenta
                e.hurt(damageSources().fireball(this, getOwner()), 12.0F * AntiWitherEntity.PLAYER_DAMAGE_MULT);
                e.igniteForSeconds(3);
            } else { // otros mobs: dano completo como antes
                e.hurt(damageSources().indirectMagic(this, getOwner()), 12.0F);
                e.igniteForSeconds(6);
            }
        }
        double x = getX(), y = getY(), z = getZ();
        sl.sendParticles(AntiWitherMod.BLUE_FLAME, x, y, z, 35, 0.6, 0.6, 0.6, 0.12);
        sl.sendParticles(AntiWitherMod.VOID_SPARK, x, y, z, 20, 0.3, 0.3, 0.3, 0.35);
        for (int i = 0; i < 20; i++) { // onda expansiva en anillo
            double a = i * Math.PI * 2 / 20;
            sl.sendParticles(AntiWitherMod.ENERGY_ORB, x, y + 0.2, z, 0, Math.cos(a) * 0.45, 0.02, Math.sin(a) * 0.45, 1.0);
        }
        sl.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 1.5F, 1.4F);
        sl.playSound(null, x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.HOSTILE, 1.5F, 0.6F);
        Vec3 mv = getDeltaMovement();
        Vec3 loc = result.getLocation().add(mv.lengthSqr() > 1.0E-4 ? mv.normalize().scale(0.5) : Vec3.ZERO);
        AntiWitherEntity.breakSphere(sl, BlockPos.containing(loc), 2, 6.0F, this, 60); // rompe bloques como el wither
        igniteArea(sl, blockPosition(), 2);
        discard();
    }

    /** Pone fuego alrededor de un punto (respeta mobGriefing). */
    public static void igniteArea(Level level, BlockPos c, int r) {
        if (!(level instanceof ServerLevel sl) || !sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -1, -r), c.offset(r, 1, r))) {
            if (p.distSqr(c) > r * r + 1) continue;
            if (level.random.nextFloat() > 0.65F) continue;
            BlockPos below = p.below();
            if (level.getBlockState(p).isAir() && level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)) {
                // Siempre fuego de almas (azul). Flag 2 = sin actualizar vecinos, para que no se apague en bloques normales.
                level.setBlock(p, Blocks.SOUL_FIRE.defaultBlockState(), 2);
            }
        }
    }
}
