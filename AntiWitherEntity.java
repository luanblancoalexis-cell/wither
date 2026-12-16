package com.antiwither;

import java.util.EnumSet;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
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
import net.minecraft.world.entity.LightningBolt;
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
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class AntiWitherEntity extends Monster {
    private static final EntityDataAccessor<Boolean> FIELD_ACTIVE =
            SynchedEntityData.defineId(AntiWitherEntity.class, EntityDataSerializers.BOOLEAN);
    /** true mientras dura la animacion de aparicion: el jefe no se ve ni muestra efectos. Empieza en true. */
    private static final EntityDataAccessor<Boolean> INTRO_ACTIVE =
            SynchedEntityData.defineId(AntiWitherEntity.class, EntityDataSerializers.BOOLEAN);

    /** Multiplicador de dano SOLO contra jugadores (los demas mobs reciben el dano completo). */
    public static final float PLAYER_DAMAGE_MULT = 0.5F;
    private static final int MAX_FIELDS = 1;
    private static final float FIELD_TRIGGER = 0.10F;
    private static final float FIELD_END = 0.35F;
    private static final float FIELD_HEAL = 0.25F;

    public final AnimationState idleState = new AnimationState();
    private final ServerBossEvent bossEvent = new ServerBossEvent(this.getDisplayName(),
            BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);

    private int fieldsUsed = 0;
    // cooldowns (ticks). Se multiplican por "aggr" segun la fase.
    private int fireCd = 30, flameCd = 100, teleportCd = 120, meteorCd = 100, novaCd = 120;
    private int flameTicks = 0, meteorTicks = 0, novaCharge = 0, sideCd = 30;
    // animacion de aparicion
    private static final int INTRO_TICKS = 170;
    private boolean introDone = false, introStarted = false;
    private int spawnTicks = 0;
    private boolean cleanIntro = false;
    // animacion de muerte
    public static final int DEATH_TICKS = 120;
    public int deathAnim = 0;
    private boolean exploded = false;
    private net.minecraft.world.entity.boss.wither.WitherBoss introWither; // wither normal que se ve durante la animacion

    public AntiWitherEntity(EntityType<? extends AntiWitherEntity> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 10, false);
        this.setNoGravity(true);
        this.xpReward = 500;
        this.setHealth(this.getMaxHealth());
        this.bossEvent.setVisible(false); // la barra solo aparece cuando termina la animacion
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 400.0)          // 200 corazones
                .add(Attributes.MOVEMENT_SPEED, 0.8)
                .add(Attributes.FLYING_SPEED, 0.8)
                .add(Attributes.FOLLOW_RANGE, 80.0)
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
        this.goalSelector.addGoal(5, new PatrolGoal());
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 32.0F));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 0, false, false, e -> !(e instanceof AntiWitherEntity)));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FIELD_ACTIVE, false);
        builder.define(INTRO_ACTIVE, true);
    }

    public boolean isIntroActive() { return this.entityData.get(INTRO_ACTIVE); }

    public boolean isFieldActive() { return this.entityData.get(FIELD_ACTIVE); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) idleState.startIfStopped(tickCount);
    }

    // Aura de particulas propias (cliente)
    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide || isIntroActive()) return; // sin aura mientras se invoca
        boolean rage = getHealth() < getMaxHealth() * 0.5F;
        for (int i = 0; i < (rage ? 3 : 1); i++) {
            level().addParticle(AntiWitherMod.BLUE_FLAME,
                    getX() + random.nextGaussian() * 0.9, getY() + 0.5 + random.nextDouble() * 3.0, getZ() + random.nextGaussian() * 0.9,
                    0, 0.03, 0);
        }
        int orbs = rage ? 3 : 2;
        double a = tickCount * 0.18;
        for (int k = 0; k < orbs; k++) {
            double aa = a + k * Math.PI * 2 / orbs;
            level().addParticle(AntiWitherMod.ENERGY_ORB, getX() + Math.cos(aa) * 2.4,
                    getY() + 1.5 + Math.sin(tickCount * 0.1) * 0.6, getZ() + Math.sin(aa) * 2.4, 0, 0, 0);
        }
    }

    // ---------------- Campo de energia + barra ----------------
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (cleanIntro) { // borra el wither normal que quedo de una animacion interrumpida
            cleanIntro = false;
            for (net.minecraft.world.entity.boss.wither.WitherBoss w : level().getEntitiesOfClass(net.minecraft.world.entity.boss.wither.WitherBoss.class,
                    getBoundingBox().inflate(8), w -> w.getTags().contains("antiwither_intro"))) w.discard();
        }
        if (!introDone) { // durante la aparicion: sin ataques, invisible e invulnerable
            tickIntro();
            bossEvent.setProgress(1.0F);
            return;
        }
        keepAltitude();
        if (tickCount % 5 == 0) breakContactBlocks();
        if (tickCount % 10 == 0) provokeMobs();
        if (tickCount % 10 == 0) seekTarget();
        float frac = getHealth() / getMaxHealth();

        if (!isFieldActive() && fieldsUsed < MAX_FIELDS && frac <= FIELD_TRIGGER) {
            entityData.set(FIELD_ACTIVE, true);
            fieldsUsed++;
            flameTicks = 0; meteorTicks = 0; novaCharge = 0;
            playSound(SoundEvents.BEACON_ACTIVATE, 5.0F, 0.5F);
            fx(AntiWitherMod.ENERGY_ORB, getX(), getY() + 2, getZ(), 80, 2.0, 0.3);
        }
        if (isFieldActive()) {
            heal(FIELD_HEAL);
            if (tickCount % 2 == 0) { // orbes que viajan hacia el jefe
                for (int i = 0; i < 8; i++) {
                    Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
                    Vec3 p = position().add(0, 2, 0).add(v.scale(5.0));
                    vel(AntiWitherMod.ENERGY_ORB, p, v.scale(-0.13));
                }
            }
            if (tickCount % 20 == 0) {
                playSound(SoundEvents.BEACON_AMBIENT, 4.0F, 1.5F);
                fx(AntiWitherMod.VOID_SPARK, getX(), getY() + 2, getZ(), 25, 1.5, 0.2);
            }
            if (tickCount % 30 == 0) fieldLightning(); // rayos a los mas cercanos
            if (getHealth() >= getMaxHealth() * FIELD_END) {
                entityData.set(FIELD_ACTIVE, false);
                playSound(SoundEvents.BEACON_DEACTIVATE, 5.0F, 0.8F);
                fx(AntiWitherMod.BLUE_FLAME, getX(), getY() + 2, getZ(), 60, 1.5, 0.25);
            }
        }
        bossEvent.setProgress(getHealth() / getMaxHealth());
    }

    // ---------------- Aparicion + tormenta ----------------
    private void tickIntro() {
        ServerLevel sl = (ServerLevel) level();
        if (!introStarted) {
            introStarted = true;
            spawnTicks = INTRO_TICKS;
            setInvisible(true);
            setInvulnerable(true);
            bossEvent.setVisible(false); // durante la animacion se ve el wither normal, no nuestra barra
            net.minecraft.world.entity.boss.wither.WitherBoss w = EntityType.WITHER.create(sl);
            if (w != null) { // primero aparece un wither normal (solo decorativo)
                w.moveTo(getX(), getY(), getZ(), 0.0F, 0.0F);
                w.setNoAi(true);
                w.setInvulnerable(true);
                w.setNoGravity(true);
                w.setSilent(true);
                w.setPersistenceRequired();
                w.addTag("antiwither_intro");
                sl.addFreshEntity(w);
                introWither = w;
            }
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 3.0F, 1.0F);
        }
        setTarget(null);
        setDeltaMovement(Vec3.ZERO);
        getNavigation().stop();

        int elapsed = INTRO_TICKS - spawnTicks;
        Vec3 c = position().add(0, 2, 0);
        if (elapsed >= 30) { // despues de un momento llegan las almas y se adhieren al wither
            float prog = (float) (elapsed - 30) / (INTRO_TICKS - 30);
            int n = 3 + (int) (prog * 10);
            for (int i = 0; i < n; i++) { // almas en espiral hacia el wither
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.6, random.nextGaussian()).normalize();
                Vec3 p = c.add(dir.scale(12 + random.nextDouble() * 6));
                Vec3 v = dir.scale(-0.34).add(new Vec3(-dir.z, 0, dir.x).scale(0.1));
                vel(AntiWitherMod.ENERGY_ORB, p, v);
            }
            fx(ParticleTypes.SOUL, c.x, c.y, c.z, 2, 2.5, 0.02);
            if (elapsed >= INTRO_TICKS - 80) fx(AntiWitherMod.ENERGY_ORB, c.x, c.y, c.z, 4, 0.7, 0.01); // se quedan pegadas
            if (spawnTicks % 20 == 0) playSound(SoundEvents.WARDEN_HEARTBEAT, 4.0F, 0.6F + prog * 0.8F);
        }

        if (spawnTicks == 4) lightning(sl, getX(), getY(), getZ()); // cae el rayo y despues aparece el jefe
        if (--spawnTicks <= 0) { // el wither normal se transforma en el Soul Charged Wither
            introDone = true;
            setInvisible(false);
            setInvulnerable(false);
            bossEvent.setVisible(true);
            if (introWither != null) { introWither.discard(); introWither = null; }
            fx(AntiWitherMod.VOID_SPARK, c.x, c.y, c.z, 200, 1.5, 0.5);
            fx(AntiWitherMod.BLUE_FLAME, c.x, c.y, c.z, 120, 1.5, 0.25);
            entityData.set(INTRO_ACTIVE, false);
            playSound(SoundEvents.ENDER_DRAGON_GROWL, 5.0F, 0.7F);
        }
    }

    private void lightning(ServerLevel sl, double x, double y, double z) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(sl);
        if (bolt != null) {
            bolt.moveTo(x, y, z);
            bolt.setVisualOnly(true);
            sl.addFreshEntity(bolt);
        }
    }

    /** Durante el campo de energia: lanza rayos a los (hasta 3) seres mas cercanos. */
    private void fieldLightning() {
        ServerLevel sl = (ServerLevel) level();
        java.util.List<LivingEntity> targets = new java.util.ArrayList<>(level().getEntitiesOfClass(LivingEntity.class,
                getBoundingBox().inflate(24), e -> e != this && e.isAlive() && e.attackable() && !(e instanceof AntiWitherEntity)
                        && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))));
        targets.sort(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(this)));
        for (int i = 0; i < Math.min(3, targets.size()); i++) {
            LivingEntity t = targets.get(i);
            Vec3 from = position().add(0, 3, 0), to = t.position().add(0, t.getBbHeight() * 0.5, 0);
            double len = from.distanceTo(to);
            for (double d = 0; d < len; d += 0.8) { // rayo de energia hasta el objetivo
                Vec3 p = from.lerp(to, d / len);
                fx(AntiWitherMod.VOID_SPARK, p.x, p.y, p.z, 1, 0.12, 0.02);
            }
            lightning(sl, t.getX(), t.getY(), t.getZ());
            t.hurt(damageSources().lightningBolt(), dmg(t, 10.0F));
            t.igniteForSeconds(t instanceof Player ? 2 : 4);
        }
    }

    /** Si no tiene objetivo, busca al ser vivo mas cercano (aunque no lo vea) en 96 bloques. */
    private void seekTarget() {
        LivingEntity cur = getTarget();
        if (cur != null && cur.isAlive()) return;
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(128),
                e -> e != this && e.isAlive() && e.attackable() && !(e instanceof AntiWitherEntity)
                        && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            double d = distanceToSqr(e);
            if (d < bd) { bd = d; best = e; }
        }
        if (best != null) setTarget(best);
    }

    /** Los mobs cercanos reaccionan: los que pueden pelear lo atacan, los que no huyen de el. */
    private void provokeMobs() {
        for (net.minecraft.world.entity.Mob m : level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                getBoundingBox().inflate(32), e -> e != this && e.isAlive() && !(e instanceof AntiWitherEntity))) {
            if (m.getAttribute(Attributes.ATTACK_DAMAGE) != null) {
                if (m.getTarget() != this) m.setTarget(this); // se defienden
            } else if (m instanceof net.minecraft.world.entity.PathfinderMob pm) {
                Vec3 v = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(pm, 16, 7, position());
                if (v != null) pm.getNavigation().moveTo(v.x, v.y, v.z, 1.4); // huyen
            }
        }
    }

    /** Rompe bloques en una esfera (explosiones/ondas). Respeta mobGriefing y la resistencia a explosiones. */
    public static int breakSphere(Level level, BlockPos c, int r, float maxResistance, net.minecraft.world.entity.Entity src, int maxBlocks) {
        if (!(level instanceof ServerLevel sl) || !sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return 0;
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-r, -r, -r), c.offset(r, r, r))) {
            if (p.distSqr(c) > r * r) continue;
            BlockState st = level.getBlockState(p);
            if (st.isAir() || st.is(BlockTags.WITHER_IMMUNE) || st.getDestroySpeed(level, p) < 0
                    || st.getBlock() instanceof LiquidBlock || st.getBlock().getExplosionResistance() > maxResistance) continue;
            if (n >= maxBlocks) break;
            sl.destroyBlock(p.immutable(), false, src);
            n++;
        }
        return n;
    }

    /** Como el wither: destruye los bloques que toca su cuerpo (menos los inmunes al wither). */
    private void breakContactBlocks() {
        if (!(level() instanceof ServerLevel sl) || !sl.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        AABB bb = getBoundingBox().inflate(1.0, 0.5, 1.0);
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(bb.minX, bb.minY, bb.minZ), BlockPos.containing(bb.maxX, bb.maxY, bb.maxZ))) {
            BlockState st = level().getBlockState(p);
            if (st.isAir() || st.is(BlockTags.WITHER_IMMUNE) || st.getDestroySpeed(level(), p) < 0 || st.getBlock() instanceof LiquidBlock) continue;
            if (n++ >= 40) break;
            sl.destroyBlock(p.immutable(), false, this);
        }
    }

    /** Nunca baja al suelo: si hay terreno a menos de 5 bloques debajo, sube. */
    private void keepAltitude() {
        Vec3 p = position();
        BlockHitResult h = level().clip(new ClipContext(p, p.add(0, -8, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (h.getType() == HitResult.Type.BLOCK && p.y - h.getLocation().y < 2.5) {
            setDeltaMovement(getDeltaMovement().add(0, 0.1, 0));
            hasImpulse = true;
        }
    }

    @Override
    public boolean hurt(DamageSource src, float amount) {
        if (isFieldActive() && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) amount *= 0.75F;
        boolean r = super.hurt(src, amount);
        if (r && !level().isClientSide && teleportCd > 20 && getTarget() != null && random.nextInt(10) == 0) {
            teleportAway(getTarget());
            teleportCd = 80;
        }
        return r;
    }

    private static float dmg(LivingEntity e, float base) {
        return e instanceof Player ? base * PLAYER_DAMAGE_MULT : base;
    }

    // ---------------- Utilidades de particulas ----------------
    private void fx(ParticleOptions p, double x, double y, double z, int n, double spread, double speed) {
        ((ServerLevel) level()).sendParticles(p, x, y, z, n, spread, spread, spread, speed);
    }

    /** Una particula con velocidad concreta (count 0 = el offset es la velocidad). */
    private void vel(ParticleOptions p, Vec3 pos, Vec3 v) {
        ((ServerLevel) level()).sendParticles(p, pos.x, pos.y, pos.z, 0, v.x, v.y, v.z, 1.0);
    }

    private Vec3 headPos(int side) {
        double yaw = Math.toRadians(yBodyRot);
        return new Vec3(getX() + Math.cos(yaw) * side * 1.3, getY() + 3.4, getZ() + Math.sin(yaw) * side * 1.3);
    }

    // ---------------- Ataques ----------------
    private void shootFireballs(LivingEntity t, int count) {
        for (int i = 0; i < count; i++) {
            Vec3 from = headPos((i % 3) - 1);
            Vec3 dir = new Vec3(t.getX() - from.x, t.getY(0.5) - from.y, t.getZ() - from.z).normalize()
                    .yRot((float) ((i - (count - 1) / 2.0) * 0.16));
            BlueFireballEntity f = new BlueFireballEntity(AntiWitherMod.BLUE_FIREBALL, level());
            f.setOwner(this);
            f.setHoming(t);
            f.setPos(from.add(dir));
            f.setDeltaMovement(dir.scale(t instanceof Player ? 0.9 : 1.3)); // mas lenta contra jugadores
            level().addFreshEntity(f);
            fx(AntiWitherMod.BLUE_FLAME, from.x, from.y, from.z, 8, 0.2, 0.05);
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 2.0F, 1.3F);
    }

    /** Como el wither normal: las dos cabezas laterales disparan cada una a un objetivo cercano al azar. */
    private void shootSideHeads() {
        java.util.List<LivingEntity> ts = level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(28),
                e -> e != this && e.isAlive() && e.attackable() && !(e instanceof AntiWitherEntity)
                        && !(e instanceof Player p && (p.isCreative() || p.isSpectator())));
        if (ts.isEmpty()) return;
        for (int side = -1; side <= 1; side += 2) {
            LivingEntity t = ts.get(random.nextInt(ts.size()));
            Vec3 from = headPos(side);
            Vec3 dir = new Vec3(t.getX() - from.x, t.getY(0.5) - from.y, t.getZ() - from.z).normalize();
            BlueFireballEntity f = new BlueFireballEntity(AntiWitherMod.BLUE_FIREBALL, level());
            f.setOwner(this);
            f.setHoming(t);
            f.setPos(from.add(dir));
            f.setDeltaMovement(dir.scale(t instanceof Player ? 0.9 : 1.3));
            level().addFreshEntity(f);
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_SHOOT, SoundSource.HOSTILE, 1.5F, 1.1F);
    }

    private void flameBreath(LivingEntity t) {
        ServerLevel sl = (ServerLevel) level();
        Vec3 o = new Vec3(getX(), getY() + 3.0, getZ());
        float sweep = (float) Math.sin((60 - flameTicks) * 0.22) * 0.5F; // barrido lateral
        Vec3 dir = t.getEyePosition().subtract(o).normalize().yRot(sweep);
        Vec3 end = o.add(dir.scale(26));
        BlockHitResult hit = level().clip(new ClipContext(o, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        Vec3 stop = hit.getLocation();
        double len = stop.distanceTo(o);

        for (double d = 1; d < len; d += 1.2) {
            Vec3 p = o.add(dir.scale(d));
            double spread = 0.15 + d * 0.03;
            sl.sendParticles(AntiWitherMod.BLUE_FLAME, p.x, p.y, p.z, 2, spread, spread, spread, 0.02);
        }
        if (tickCount % 3 == 0) {
            AABB box = new AABB(o, stop).inflate(2.5);
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, box,
                    e -> e != this && e.isAlive() && !(e instanceof AntiWitherEntity))) {
                Vec3 toE = e.getBoundingBox().getCenter().subtract(o);
                double proj = toE.dot(dir);
                if (proj < 0 || proj > len + 1) continue;
                if (toE.subtract(dir.scale(proj)).length() < 2.2) {
                    e.hurt(damageSources().mobAttack(this), dmg(e, 7.0F));
                    e.igniteForSeconds(e instanceof Player ? 4 : 8);
                }
            }
        }
        if (tickCount % 5 == 0 && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos center = hit.getBlockPos().relative(hit.getDirection());
            BlueFireballEntity.igniteArea(level(), center, 3);
            fx(AntiWitherMod.BLUE_FLAME, stop.x, stop.y + 0.3, stop.z, 8, 0.5, 0.1);
            fx(AntiWitherMod.VOID_SPARK, stop.x, stop.y + 0.3, stop.z, 4, 0.4, 0.15);
        }
        if (tickCount % 6 == 0) playSound(SoundEvents.BLAZE_SHOOT, 2.0F, 0.7F);
    }

    /** Lluvia de meteoros azules sobre el objetivo. */
    private void spawnMeteor(LivingEntity t) {
        double x = t.getX() + random.nextGaussian() * 5, z = t.getZ() + random.nextGaussian() * 5;
        Vec3 base = new Vec3(x, t.getY() + 2, z);
        BlockHitResult h = level().clip(new ClipContext(base, base.add(0, 22, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        double y = h.getType() == HitResult.Type.MISS ? base.y + 22 : h.getLocation().y - 1.0;
        if (y < base.y + 4) return;
        BlueFireballEntity f = new BlueFireballEntity(AntiWitherMod.BLUE_FIREBALL, level());
        f.setOwner(this);
        f.setPos(x, y, z);
        f.setDeltaMovement(0, -1.3, 0);
        level().addFreshEntity(f);
        fx(AntiWitherMod.VOID_SPARK, x, t.getY() + 0.2, z, 10, 0.7, 0.02); // marca donde va a caer
    }

    /** Onda expansiva: empuja y quema a todo lo cercano. */
    private void nova() {
        ServerLevel sl = (ServerLevel) level();
        Vec3 c = position().add(0, 1.5, 0);
        for (int ring = 0; ring < 3; ring++) {
            ParticleOptions p = ring == 1 ? AntiWitherMod.BLUE_FLAME : AntiWitherMod.VOID_SPARK;
            double sp = ring == 1 ? 1.0 : 1.6 - ring * 0.15;
            for (int i = 0; i < 48; i++) {
                double a = i * Math.PI * 2 / 48;
                sl.sendParticles(p, c.x, c.y - ring * 0.6, c.z, 0, Math.cos(a) * sp, 0.03, Math.sin(a) * sp, 1.0);
            }
        }
        fx(AntiWitherMod.ENERGY_ORB, c.x, c.y, c.z, 60, 1.0, 0.4);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.HOSTILE, 4.0F, 0.8F);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3.0F, 0.7F);
        breakSphere(level(), blockPosition().above(), 5, 6.0F, this, 150); // la onda rompe bloques cercanos
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(12),
                e -> e != this && e.isAlive() && !(e instanceof AntiWitherEntity))) {
            if (e.distanceTo(this) > 12) continue;
            e.hurt(damageSources().mobAttack(this), dmg(e, 9.0F));
            e.igniteForSeconds(e instanceof Player ? 2 : 4);
            Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
            e.push(away.x * 1.8, 0.7, away.z * 1.8);
            e.hurtMarked = true;
        }
    }

    private void teleportAway(LivingEntity t) {
        for (int i = 0; i < 20; i++) {
            double ang = random.nextDouble() * Math.PI * 2;
            double dist = 14 + random.nextDouble() * 12;
            double x = t.getX() + Math.cos(ang) * dist;
            double z = t.getZ() + Math.sin(ang) * dist;
            double y = t.getY() + 4 + random.nextDouble() * 8;
            AABB box = getBoundingBox().move(x - getX(), y - getY(), z - getZ());
            if (level().noCollision(this, box)) {
                Vec3 from = position().add(0, 2, 0), to = new Vec3(x, y + 2, z);
                fx(AntiWitherMod.VOID_SPARK, from.x, from.y, from.z, 60, 1.0, 0.3);
                for (int k = 0; k <= 20; k++) { // estela entre origen y destino
                    Vec3 p = from.lerp(to, k / 20.0);
                    fx(AntiWitherMod.BLUE_FLAME, p.x, p.y, p.z, 2, 0.15, 0.01);
                }
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 3.0F, 0.6F);
                moveTo(x, y, z);
                getNavigation().stop();
                fx(AntiWitherMod.VOID_SPARK, to.x, to.y, to.z, 60, 1.0, 0.3);
                level().playSound(null, x, y, z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 3.0F, 0.6F);
                fireCd = 0; // al aparecer dispara de inmediato
                return;
            }
        }
    }

    /** Sin objetivo no se queda quieto: patrulla volando hacia puntos lejanos hasta encontrar algo. */
    private class PatrolGoal extends Goal {
        private Vec3 dest;
        private int timer;

        PatrolGoal() { setFlags(EnumSet.of(Flag.MOVE)); }

        @Override public boolean canUse() { return introDone && getTarget() == null; }

        @Override public void start() { pick(); }

        @Override public boolean canContinueToUse() { return canUse(); }

        private void pick() {
            double a = random.nextDouble() * Math.PI * 2, d = 30 + random.nextDouble() * 30;
            double y = Math.max(level().getMinBuildHeight() + 10, Math.min(level().getMaxBuildHeight() - 10, getY() + (random.nextDouble() - 0.5) * 10));
            dest = new Vec3(getX() + Math.cos(a) * d, y, getZ() + Math.sin(a) * d);
            timer = 120 + random.nextInt(60);
        }

        @Override public void tick() {
            if (dest == null || --timer <= 0 || distanceToSqr(dest) < 9) pick();
            getMoveControl().setWantedPosition(dest.x, dest.y, dest.z, 1.4);
        }
    }

    private class CombatGoal extends Goal {
        CombatGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() {
            LivingEntity t = getTarget();
            return introDone && t != null && t.isAlive();
        }

        @Override public void tick() {
            LivingEntity t = getTarget();
            if (t == null) return;
            getLookControl().setLookAt(t, 30.0F, 30.0F);

            float hp = getHealth() / getMaxHealth();
            double aggr = hp < 0.25F ? 0.5 : hp < 0.5F ? 0.7 : 1.0; // cuanto menos vida, mas rapido ataca
            double dist = distanceTo(t);
            boolean vsPlayer = t instanceof Player;
            double slow = vsPlayer ? 1.3 : 1.0; // ataca menos seguido a jugadores

            // Movimiento agresivo: se pega al objetivo y lo rodea rapido
            double radius = dist > 20 ? 1 : (vsPlayer ? 6 : 9);
            double a = tickCount * 0.04 * (hp < 0.5F ? 1.6 : 1.0);
            getMoveControl().setWantedPosition(t.getX() + Math.cos(a) * radius,
                    t.getY() + (vsPlayer ? 3.0 : 7.0) + Math.sin(tickCount * 0.07) * 1.5, t.getZ() + Math.sin(a) * radius,
                    dist > 20 ? 2.8 : (vsPlayer ? 1.0 : 1.5)); // lejos: va directo y muy rapido

            if (isFieldActive()) return; // mientras se cura no ataca

            if (novaCharge > 0) { // carga la onda expansiva (se queda quieto, particulas convergen)
                novaCharge--;
                for (int i = 0; i < 6; i++) {
                    Vec3 v = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
                    vel(AntiWitherMod.ENERGY_ORB, position().add(0, 2, 0).add(v.scale(6)), v.scale(-0.25));
                }
                if (novaCharge == 0) nova();
            }
            if (flameTicks > 0) { flameBreath(t); flameTicks--; }

            if (meteorTicks > 0) {
                meteorTicks--;
                if (meteorTicks % 3 == 0) spawnMeteor(t);
            }

            // aviso visual antes de disparar
            if (fireCd <= 5) {
                for (int s = -1; s <= 1; s++) {
                    Vec3 h = headPos(s);
                    fx(AntiWitherMod.ENERGY_ORB, h.x, h.y, h.z, 1, 0.35, 0.01);
                }
            }
            if (--fireCd <= 0 && (hasLineOfSight(t) || random.nextInt(4) == 0)) {
                int count = hp < 0.25F ? 3 : hp < 0.5F ? 2 : 1; // salvas mas chicas pero mucho mas seguidas
                if (vsPlayer) count = Math.min(count, 2);
                shootFireballs(t, count);
                fireCd = (int) (8 * aggr * slow) + random.nextInt(3);
            }
            if (--sideCd <= 0) { // las cabezas laterales disparan a otros objetivos
                shootSideHeads();
                sideCd = (int) (22 * aggr * slow);
            }
            if (--flameCd <= 0 && dist < 30) {
                flameTicks = 60;
                flameCd = (int) (130 * aggr * slow);
                playSound(SoundEvents.BLAZE_SHOOT, 3.0F, 0.5F);
            }
            if (--meteorCd <= 0 && hp < 0.75F) {
                meteorTicks = vsPlayer ? 24 : 36;
                meteorCd = (int) (260 * aggr * slow);
                playSound(SoundEvents.WITHER_AMBIENT, 4.0F, 0.6F);
            }
            if (--novaCd <= 0 && dist < 14) {
                novaCharge = 25;
                novaCd = (int) (200 * aggr * slow);
                playSound(SoundEvents.WARDEN_SONIC_CHARGE, 4.0F, 0.9F);
            }
            if (--teleportCd <= 0) {
                teleportAway(t);
                teleportCd = (int) (130 * aggr) + random.nextInt(60);
            }
        }
    }

    // ---------------- Muerte y varios ----------------
    /** Muerte: tiembla, las almas salen de su cuerpo, se desintegra poco a poco y explota al final. */
    @Override
    protected void tickDeath() {
        deathAnim++;
        setDeltaMovement(Vec3.ZERO);
        if (!level().isClientSide) {
            float prog = Math.min(1.0F, (float) deathAnim / DEATH_TICKS);
            Vec3 c = position().add(0, 1.8, 0);
            if (deathAnim == 1) bossEvent.setProgress(0.0F);
            int n = 2 + (int) (prog * 8);
            for (int i = 0; i < n; i++) { // las almas salen disparadas del cuerpo
                Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian() * 0.7, random.nextGaussian()).normalize();
                vel(AntiWitherMod.ENERGY_ORB, c.add(dir.scale(0.8)), dir.scale(0.12 + prog * 0.3));
            }
            fx(ParticleTypes.SOUL, c.x, c.y, c.z, 2, 1.0, 0.04);
            fx(AntiWitherMod.BLUE_FLAME, c.x, c.y, c.z, 1 + (int) (prog * 4), 1.0, 0.05);
            if (deathAnim % 10 == 0) playSound(SoundEvents.WARDEN_HEARTBEAT, 4.0F, 0.5F + prog);
            if (deathAnim % 25 == 0) playSound(SoundEvents.WITHER_HURT, 3.0F, 0.5F + prog * 0.5F);
        }
        if (deathAnim < DEATH_TICKS) return;

        if (!level().isClientSide && !exploded) {
            exploded = true;
            finalExplosion();
        }
        deathTime = 19; // el tickDeath normal termina: da la experiencia y elimina la entidad
        super.tickDeath();
    }

    private void finalExplosion() {
        ServerLevel sl = (ServerLevel) level();
        Vec3 c = position().add(0, 1.8, 0);
        sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        fx(AntiWitherMod.VOID_SPARK, c.x, c.y, c.z, 300, 2.0, 0.6);
        fx(AntiWitherMod.BLUE_FLAME, c.x, c.y, c.z, 200, 2.0, 0.4);
        fx(AntiWitherMod.ENERGY_ORB, c.x, c.y, c.z, 150, 2.0, 0.5);
        for (int i = 0; i < 64; i++) { // anillo de almas
            double a = i * Math.PI * 2 / 64;
            vel(AntiWitherMod.ENERGY_ORB, c, new Vec3(Math.cos(a) * 1.2, 0.05, Math.sin(a) * 1.2));
        }
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 6.0F, 0.6F);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.HOSTILE, 4.0F, 0.6F);
        lightning(sl, getX(), getY(), getZ());
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(10),
                e -> e != this && e.isAlive() && !(e instanceof AntiWitherEntity))) {
            e.hurt(damageSources().explosion(this, this), dmg(e, 15.0F));
            Vec3 away = e.position().subtract(position()).multiply(1, 0, 1);
            away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
            e.push(away.x * 1.5, 0.6, away.z * 1.5);
            e.hurtMarked = true;
        }
        breakSphere(level(), blockPosition(), 4, 6.0F, this, 200);
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        spawnAtLocation(new ItemStack(AntiWitherMod.SOUL_NETHER_STAR));
    }

    @Override public void setCustomName(Component name) { super.setCustomName(name); bossEvent.setName(getDisplayName()); }
    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossEvent.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossEvent.removePlayer(p); }

    @Override public void addAdditionalSaveData(CompoundTag tag) { super.addAdditionalSaveData(tag); tag.putInt("FieldsUsed", fieldsUsed); tag.putBoolean("IntroDone", introDone); tag.putInt("SpawnTicks", spawnTicks); }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        fieldsUsed = tag.getInt("FieldsUsed");
        introDone = !tag.contains("IntroDone") || tag.getBoolean("IntroDone");
        spawnTicks = tag.getInt("SpawnTicks");
        introStarted = spawnTicks > 0;
        if (!introDone && spawnTicks > 0) { // se guardo a mitad de la animacion: se salta
            introDone = true;
            spawnTicks = 0;
            cleanIntro = true;
            setInvisible(false);
            setInvulnerable(false);
        }
        entityData.set(INTRO_ACTIVE, !introDone);
        bossEvent.setVisible(introDone);
        if (hasCustomName()) bossEvent.setName(getDisplayName());
    }

    @Override
    public void remove(net.minecraft.world.entity.Entity.RemovalReason reason) {
        if (introWither != null) { introWither.discard(); introWither = null; }
        super.remove(reason);
    }

    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean causeFallDamage(float f, float g, DamageSource s) { return false; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.WITHER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.WITHER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.WITHER_DEATH; }
}
