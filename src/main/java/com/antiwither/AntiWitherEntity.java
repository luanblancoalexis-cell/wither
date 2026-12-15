package com.antiwither;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AnimationState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class AntiWitherEntity extends Monster {
    private static final EntityDataAccessor<Boolean> FIELD_ACTIVE =
            SynchedEntityData.defineId(AntiWitherEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int MAX_FIELDS = 2;          // veces que puede usar el campo de energia
    private static final float FIELD_TRIGGER = 0.10F; // se activa con 10% de vida
    private static final float FIELD_END = 0.50F;     // termina al recuperar 50%
    private static final float FIELD_HEAL = 0.4F;     // vida por tick (8 HP/s)

    public final AnimationState idleState = new AnimationState();
    private final ServerBossEvent bossEvent = new ServerBossEvent(this.getDisplayName(),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);

    private int fieldsUsed = 0;
    private int fireCd = 60, flameCd = 160, teleportCd = 200, flameTicks = 0;

    public AntiWitherEntity(EntityType<? extends AntiWitherEntity> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 10, false);
        this.setNoGravity(true);
        this.xpReward = 500;
        this.setHealth(this.getMaxHealth());
    }

    // 200 corazones = 400 de vida
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 400.0)
                .add(Attributes.MOVEMENT_SPEED, 0.6)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new CombatGoal());
        this.goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FIELD_ACTIVE, false);
    }

    public boolean isFieldActive() { return this.entityData.get(FIELD_ACTIVE); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) idleState.startIfStopped(tickCount);
    }

    // ---------------- Campo de energia + barra de vida ----------------
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        float frac = getHealth() / getMaxHealth();

        if (!isFieldActive() && fieldsUsed < MAX_FIELDS && frac <= FIELD_TRIGGER) {
            entityData.set(FIELD_ACTIVE, true);
            fieldsUsed++;
            flameTicks = 0;
            playSound(SoundEvents.BEACON_ACTIVATE, 5.0F, 0.5F);
        }
        if (isFieldActive()) {
            heal(FIELD_HEAL);
            if (tickCount % 2 == 0) {
                ServerLevel sl = (ServerLevel) level();
                for (int i = 0; i < 12; i++) {
                    Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize().scale(4.5);
                    sl.sendParticles(ParticleTypes.END_ROD, getX() + v.x, getY() + 2 + v.y, getZ() + v.z, 1, 0, 0, 0, 0);
                }
            }
            if (getHealth() >= getMaxHealth() * FIELD_END) {
                entityData.set(FIELD_ACTIVE, false);
                playSound(SoundEvents.BEACON_DEACTIVATE, 5.0F, 0.8F);
            }
        }
        bossEvent.setProgress(getHealth() / getMaxHealth());
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (isFieldActive() && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) amount *= 0.4F; // escudo
        boolean r = super.hurt(src, amount);
        if (r && !level().isClientSide && teleportCd > 20 && getTarget() != null && random.nextInt(12) == 0) {
            teleportAway(getTarget());
            teleportCd = 100;
        }
        return r;
    }

    // ---------------- Ataques ----------------
    private void shootFireballs(LivingEntity t) {
        int count = getHealth() / getMaxHealth() < 0.5F ? 3 : 1;
        double yaw = Math.toRadians(yBodyRot);
        for (int i = 0; i < count; i++) {
            double side = random.nextBoolean() ? 1.3 : -1.3;
            Vec3 from = new Vec3(getX() + Math.cos(yaw) * side, getY() + 3.4, getZ() + Math.sin(yaw) * side);
            double spread = i == 0 ? 0 : 2.5;
            Vec3 dir = new Vec3(t.getX() - from.x + random.nextGaussian() * spread,
                    t.getY(0.5) - from.y,
                    t.getZ() - from.z + random.nextGaussian() * spread).normalize();
            BlueFireballEntity f = new BlueFireballEntity(AntiWitherMod.BLUE_FIREBALL, level());
            f.setOwner(this);
            f.setPos(from.add(dir));
            f.setDeltaMovement(dir.scale(1.1));
            level().addFreshEntity(f);
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 2.0F, 1.2F);
    }

    private void flameBreath(LivingEntity t) {
        ServerLevel sl = (ServerLevel) level();
        Vec3 o = new Vec3(getX(), getY() + 3.0, getZ());
        Vec3 dir = t.getEyePosition().subtract(o).normalize();
        Vec3 end = o.add(dir.scale(24));
        BlockHitResult hit = level().clip(new ClipContext(o, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 stop = hit.getLocation();
        double len = stop.distanceTo(o);

        for (double d = 1; d < len; d += 0.8) {
            Vec3 p = o.add(dir.scale(d));
            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y, p.z, 2, 0.25, 0.25, 0.25, 0.01);
        }
        if (tickCount % 4 == 0) {
            AABB box = new AABB(o, stop).inflate(2.0);
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != this && e.isAlive() && !(e instanceof AntiWitherEntity))) {
                Vec3 toE = e.getBoundingBox().getCenter().subtract(o);
                double proj = toE.dot(dir);
                if (proj < 0 || proj > len + 1) continue;
                if (toE.subtract(dir.scale(proj)).length() < 2.0) {
                    e.hurt(damageSources().mobAttack(this), 5.0F);
                    e.igniteForSeconds(6);
                }
            }
        }
        if (tickCount % 8 == 0 && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos center = hit.getBlockPos().relative(hit.getDirection());
            BlueFireballEntity.igniteArea(level(), center, 2); // fuego en el impacto
        }
        if (tickCount % 6 == 0) playSound(SoundEvents.BLAZE_SHOOT, 2.0F, 0.7F);
    }

    private void teleportAway(LivingEntity t) {
        for (int i = 0; i < 20; i++) {
            double ang = random.nextDouble() * Math.PI * 2;
            double dist = 18 + random.nextDouble() * 10;
            double x = t.getX() + Math.cos(ang) * dist;
            double z = t.getZ() + Math.sin(ang) * dist;
            double y = t.getY() + 4 + random.nextDouble() * 8;
            AABB box = getBoundingBox().move(x - getX(), y - getY(), z - getZ());
            if (level().noCollision(this, box)) {
                ServerLevel sl = (ServerLevel) level();
                sl.sendParticles(ParticleTypes.PORTAL, getX(), getY() + 2, getZ(), 50, 0.8, 1.5, 0.8, 0.2);
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 3.0F, 0.6F);
                moveTo(x, y, z);
                getNavigation().stop();
                sl.sendParticles(ParticleTypes.PORTAL, x, y + 2, z, 50, 0.8, 1.5, 0.8, 0.2);
                level().playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 3.0F, 0.6F);
                return;
            }
        }
    }

    private class CombatGoal extends Goal {
        CombatGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() {
            LivingEntity t = getTarget();
            return t != null && t.isAlive();
        }

        @Override public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30.0F, 30.0F);
            // vuela en circulos alrededor del objetivo
            double a = tickCount * 0.025;
            getMoveControl().setWantedPosition(t.getX() + Math.cos(a) * 12,
                    t.getY() + 6 + Math.sin(tickCount * 0.05) * 2, t.getZ() + Math.sin(a) * 12, 1.0);

            if (isFieldActive()) return; // mientras se cura no ataca

            if (flameTicks > 0) { flameBreath(t); flameTicks--; return; }

            if (--fireCd <= 0 && hasLineOfSight(t)) {
                shootFireballs(t);
                fireCd = getHealth() / getMaxHealth() < 0.5F ? 25 : 40;
            }
            if (--flameCd <= 0 && distanceToSqr(t) < 30 * 30) {
                flameTicks = 50;
                flameCd = 240;
            }
            if (--teleportCd <= 0) {
                teleportAway(t);
                teleportCd = 200 + random.nextInt(100);
            }
        }
    }

    // ---------------- Varios ----------------
    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        spawnAtLocation(new ItemStack(Items.NETHER_STAR, 3));
    }

    @Override public void setCustomName(Component name) { super.setCustomName(name); bossEvent.setName(getDisplayName()); }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossEvent.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossEvent.removePlayer(p); }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("FieldsUsed", fieldsUsed); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        fieldsUsed = tag.getInt("FieldsUsed");
        if (hasCustomName()) bossEvent.setName(getDisplayName());
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean causeFallDamage(float f, float g, DamageSource s) { return false; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.WITHER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.WITHER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WITHER_DEATH; }
}
