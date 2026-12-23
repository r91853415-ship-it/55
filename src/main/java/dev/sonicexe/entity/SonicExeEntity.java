package dev.sonicexe.entity;

import dev.sonicexe.Lines;
import dev.sonicexe.MiniGames;
import dev.sonicexe.ModEntities;
import dev.sonicexe.Loot;
import dev.sonicexe.PlayerProfile;
import dev.sonicexe.RageEvent;
import dev.sonicexe.ai.Digger;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ai.goal.BreakDoorGoal;
import net.minecraft.entity.ai.goal.SwimGoal;
import net.minecraft.entity.ai.pathing.MobNavigation;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.attribute.DefaultAttributeContainer;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Sonic.exe v4 -- охотник с настоящим ИИ.
 *
 * ВОСПРИЯТИЕ: зрение (конус, дальность зависит от света/крадётся/бежит/невидимости, нужна прямая видимость) и слух;
 * шкала "осведомлённости" 0..100 растёт, когда он тебя видит/слышит, и падает, когда нет.
 * РЕЖИМЫ: HUNT (знает, где ты) -> SEARCH (потерял: обходит точки вокруг последнего места, нюхает, слушает, осматривается)
 *   -> WANDER (бродит по миру, ходит по твоим старым местам, иногда "чует" тебя издалека, присаживается, ждёт в засаде)
 *   INVESTIGATE (идёт на шум / подозрительное место).
 * РУКИ: быстро ломает любые блоки на пути (до 3 разом), строит мосты, столбы, копает вниз (см. Digger).
 * БОЙ: 6 видов атак с замахом, прыжок-наскок, перекат от стрел, Spin Dash с упреждением, ярость -- редкая.
 */
public class SonicExeEntity extends HostileEntity {

    // ===================== НАСТРОЙКИ =====================
    public static final double MAX_HEALTH  = 220.0;
    public static final double BASE_SPEED  = 0.28;
    public static final double BASE_DAMAGE = 4.0;
    private static final double ARMOR      = 6.0;
    private static final double DASH_SPEED = 0.65;
    private static final double DASH_DMG_MULT = 1.2;
    public static final int STAGGER_TICKS  = 20 * 35;
    private static final int RAGE_TICKS    = 1800;       // 1 минута 30 секунд
    private static final int RAGE_COOLDOWN = 6000;        // ярость редкая: после неё 5 минут покоя
    private static final double RAGE_BOOST = 0.25;
    private static final int SAY_GAP = 20 * 30;           // пауза между репликами в чате (и озвучкой)
    private static final boolean WATCH_FREEZE = true;
    private static final double SIGHT_RANGE = 64.0;       // базовая дальность зрения
    private static final int WANDER_HINT_PERIOD = 900;    // раз в ~45 с он может "почуять" направление на игрока
    private static final UUID DEFEAT_ID = UUID.fromString("0b6f3c52-7d1e-4c0a-8a31-5e2a9d4c7f10");
    private static final UUID RAGE_ID = UUID.fromString("5d7c1c3e-2b8a-4a55-9a64-0d2f1b7e9c11");
    // =====================================================

    private enum State { FREE, CHARGING, DASHING, LEAPING, ROLLING, STAGGERED, CASTING, SLAMMING, HOMING, METEOR }
    private enum Mode { HUNT, INVESTIGATE, SEARCH, WANDER }

    private State state = State.FREE;
    private Mode mode = Mode.WANDER;

    // восприятие
    private float awareness;
    private Vec3d lastKnown = null, lastVel = Vec3d.ZERO;
    private int ticksSinceSeen = 999, noiseTimer;
    private boolean sees, heard;

    // поиск / блуждание
    private int searchLeft, wanderCd, wanderTicks, hintCd = WANDER_HINT_PERIOD, restCd = 1500, idleCd;
    private Vec3d dest = null;
    private int destTimeout;

    // действия-анимации (стоит на месте и играет анимацию)
    private int actionTicks, actionAnim;
    private boolean actionIsEmote;
    private int emerge;

    // способности/кулдауны
    private RageEvent rageEvent;
    private int attackCd, atkWindup, atkPendingKind, combo, comboTimer, dashCd = 100, blackoutCd = 400, glitchCd, rageCd = 1500, sayCd;
    private int meleeDodgeCd, lastHurtAge, blindTicks;
    private int sonarCd = 300, dodgeCd, aerialCd, noiseCd, watchCd, emoteCd = 300, leapCd = 200;
    private int chargeTicks, dashTicks, leapTicks, rollTicks, staggerTicks, rageTicks, rageIntro, glitchTicks;
    private Vec3d dashDir = Vec3d.ZERO, rollDir = Vec3d.ZERO;
    private boolean dashHit, leapHit, doubleJumpReady = true, saidLow, listening, stalking;
    private double scale = 1.0, pace = 1.0;
    private int hitsRecent, meleeHits, rangedHits, memIdx, atkSeq;
    private final Vec3d[] memory = new Vec3d[8];

    // движение
    private Vec3d lastCheckPos = Vec3d.ZERO;
    private int stuckTicks;
    private boolean noPath;
    private final Digger digger = new Digger(this);

    private PlayerProfile.Strategy strategy = PlayerProfile.Strategy.HUNTER;

    // синхронизация с клиентом
    private static final TrackedData<Integer> ANIM = DataTracker.registerData(SonicExeEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> ATK = DataTracker.registerData(SonicExeEntity.class, TrackedDataHandlerRegistry.INTEGER);
    private static final TrackedData<Integer> FLAGS = DataTracker.registerData(SonicExeEntity.class, TrackedDataHandlerRegistry.INTEGER);
    // клиентские поля для плавных анимаций
    private int clientAnim, prevAnim, animStartAge, clientAtkRaw, atkKind, atkStartAge;

    public SonicExeEntity(EntityType<? extends HostileEntity> type, World world) {
        super(type, world);
        this.setPersistent();
        this.experiencePoints = 0;
        if (getNavigation() instanceof MobNavigation nav) nav.setCanPathThroughDoors(true);
        this.emerge = 32;
    }

    @Override
    protected void initDataTracker() {
        super.initDataTracker();
        this.dataTracker.startTracking(ANIM, 0);
        this.dataTracker.startTracking(ATK, 0);
        this.dataTracker.startTracking(FLAGS, 0);
    }

    public int getAnim() { return this.dataTracker.get(ANIM); }
    public int getPrevAnim() { return prevAnim; }
    public int getAnimStartAge() { return animStartAge; }
    public int getAtkKind() { return atkKind; }
    public int getAtkStartAge() { return atkStartAge; }
    public boolean isRaging() { return (this.dataTracker.get(FLAGS) & 1) != 0; }

    @Override
    public void tick() {
        super.tick();
        if (getWorld().isClient) {
            int a = this.dataTracker.get(ANIM);
            if (a != clientAnim) { prevAnim = clientAnim; clientAnim = a; animStartAge = age; }
            int raw = this.dataTracker.get(ATK);
            if (raw != clientAtkRaw) { clientAtkRaw = raw; atkKind = raw / 1000; atkStartAge = age; }
        }
    }

    public static DefaultAttributeContainer.Builder createAttributes() {
        return HostileEntity.createHostileAttributes()
                .add(EntityAttributes.GENERIC_MAX_HEALTH, MAX_HEALTH)
                .add(EntityAttributes.GENERIC_MOVEMENT_SPEED, BASE_SPEED)
                .add(EntityAttributes.GENERIC_ATTACK_DAMAGE, BASE_DAMAGE)
                .add(EntityAttributes.GENERIC_FOLLOW_RANGE, 128.0)
                .add(EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE, 1.0)
                .add(EntityAttributes.GENERIC_ARMOR, ARMOR);
    }

    @Override
    protected void initGoals() {
        this.goalSelector.add(0, new SwimGoal(this));
        this.goalSelector.add(1, new BreakDoorGoal(this, difficulty -> true));
    }

    // ===================== ПУБЛИЧНЫЙ API (мини-игры, шум) =====================

    public static SonicExeEntity nearestTo(ServerWorld w, Vec3d pos) {
        List<SonicExeEntity> l = w.getEntitiesByType(ModEntities.SONIC_EXE, new Box(pos, pos).expand(200), e -> true);
        return l.isEmpty() ? null : l.get(0);
    }

    public void startRage(PlayerEntity prey, int ticks) {
        if (rageEvent != null) { rageEvent.finish(); rageEvent = null; }
        rageTicks = Math.max(ticks, RAGE_TICKS);
        if (prey instanceof ServerPlayerEntity sp) rageEvent = new RageEvent(this, sp, rageTicks);
        rageIntro = dev.sonicexe.Voice.has("rage_intro") ? 105 : 30;   // если есть клип -- стоит и говорит, пока он звучит
        rageCd = RAGE_COOLDOWN;
        awareness = 100;
        mode = Mode.HUNT;
        cancelAction();
        applyRageModifiers(true);
        playSound(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 2f, 0.7f);
        if (prey != null) {
            sayCd = SAY_GAP;
            Lines.speak(prey, "Ready or not?! HERE I COME!");
            if (getWorld() instanceof ServerWorld vw) dev.sonicexe.Voice.playAt(vw, prey.getX(), prey.getY() + 1.5, prey.getZ(), "rage_intro", 3.0f);
        }
    }

    public void forceStagger(PlayerEntity attacker, boolean drops, int ticks) {
        if (state != State.STAGGERED && getWorld() instanceof ServerWorld sw) enterStagger(sw, attacker, drops, ticks);
    }

    /** Sonic "услышал" шум: идёт проверять источник (не телепортируется). */
    public void hearNoise(Vec3d loc, PlayerEntity p) {
        if (state == State.STAGGERED || emerge > 0) return;
        awareness = Math.min(70f, Math.max(awareness, 0f) + 28f);
        lastKnown = loc.add((random.nextDouble() - 0.5) * 6, 0, (random.nextDouble() - 0.5) * 6);
        lastVel = Vec3d.ZERO;
        ticksSinceSeen = Math.max(ticksSinceSeen, 40);
        noiseTimer = 200;
        if (mode != Mode.HUNT) {
            mode = Mode.INVESTIGATE;
            cancelAction();
            if (noiseCd == 0) { noiseCd = 300; say(p, Lines.NOISE, false); }
        }
    }

    /** Мини-игра "Тишина": появляется рядом, пока ты замер. */
    public void visit(PlayerEntity p) {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        BlockPos sp = findSpotHidden(sw, p.getBlockPos(), p, 8, 12, random);
        if (sp != null) teleportTo(sw, sp);
    }

    // ============================== ГЛАВНЫЙ ЦИКЛ ==============================

    @Override
    protected void mobTick() {
        super.mobTick();
        if (!(getWorld() instanceof ServerWorld sw)) return;
        tickCooldowns();
        digger.rage = rageTicks > 0;
        digger.tick(sw);
        tickSpikes(sw);

        if (state == State.STAGGERED) { tickStagger(sw); publish(); return; }

        if (emerge > 0) {                     // появление: стоит и "вылезает"
            emerge--;
            getNavigation().stop();
            if (emerge == 31) sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_ENDERMAN_STARE, SoundCategory.HOSTILE, 1f, 0.5f);
            publish();
            return;
        }

        PlayerEntity prey = sw.getClosestPlayer(getX(), getY(), getZ(), 300, true);
        if (prey == null || !prey.isAlive()) {
            getNavigation().stop(); digger.clear(sw); mode = Mode.WANDER; publish(); return;
        }

        PlayerProfile prof = PlayerProfile.get(prey);
        MiniGames.Game game = MiniGames.of(prey);
        strategy = prof.strategy;
        listening = game != null && game.type == MiniGames.Type.SILENCE;
        scale = Math.max(0.4, 1.0 - prof.gear / 50.0) * ((game != null && !listening) ? 0.6 : 1.0);
        pace = MathHelper.clamp(1.2 - hitsRecent * 0.04 - (prey.getHealth() <= 6f ? 0.1 : 0.0), 0.85, 1.3);
        double dist = distanceTo(prey);

        updateSenses(sw, prey, prof, dist);
        updateMode(sw, prey, dist);
        updateRage(prey);
        int phNow = phaseNow();
        if (phNow > phase && state == State.FREE && !listening && rageIntro == 0) {       // новая фаза боя: рывок силы
            phase = phNow;
            beginCast(CAST_POWER, 44);
        }

        stalking = false;
        if (state == State.CHARGING) tickCharge(sw, prey, prof);
        else if (state == State.DASHING) tickDash(sw, prey);
        else if (state == State.LEAPING) tickLeap(sw, prey);
        else if (state == State.ROLLING) tickRoll();
        else if (state == State.CASTING) tickCast(sw, prey, prof);
        else if (state == State.SLAMMING) tickSlam(sw, prey);
        else if (state == State.HOMING) tickHoming(sw, prey, prof);
        else if (state == State.METEOR) tickMeteor(sw, prey);
        else if (rageIntro > 0) { rageIntro--; getNavigation().stop(); getLookControl().lookAt(prey, 60f, 60f); }
        else if (atkWindup > 0) tickWindup(sw, prey);
        else if (actionTicks > 0) tickAction(prey, dist);
        else {
            switch (mode) {
                case HUNT -> tickHunt(sw, prey, prof, dist);
                case INVESTIGATE -> tickInvestigate(sw, prey);
                case SEARCH -> tickSearch(sw, prey);
                case WANDER -> tickWander(sw, prey, dist);
            }
        }
        antiStuckTeleport(sw, prey, dist);
        publish();
    }

    private void tickCooldowns() {
        if (attackCd > 0) attackCd--;
        if (dashCd > 0) dashCd--;
        if (blackoutCd > 0) blackoutCd--;
        if (glitchCd > 0) glitchCd--;
        if (rageCd > 0 && rageTicks == 0) rageCd--;
        if (wanderCd > 0) wanderCd--;
        if (sayCd > 0) sayCd--;
        if (sonarCd > 0) sonarCd--;
        if (dodgeCd > 0) dodgeCd--;
        if (aerialCd > 0) aerialCd--;
        if (noiseCd > 0) noiseCd--;
        if (watchCd > 0) watchCd--;
        if (emoteCd > 0) emoteCd--;
        if (leapCd > 0) leapCd--;
        if (abGap > 0) abGap--;
        for (int i = 0; i < abCd.length; i++) if (abCd[i] > 0) abCd[i]--;
        if (meleeDodgeCd > 0) meleeDodgeCd--;
        if (blindTicks > 0) blindTicks--;
        if (age % 40 == 0 && age - lastHurtAge > 200 && getHealth() < getMaxHealth() && state != State.STAGGERED) heal(2f);   // регенерация
        if (idleCd > 0) idleCd--;
        if (noiseTimer > 0) noiseTimer--;
        if (comboTimer > 0 && --comboTimer == 0) combo = 0;
        if (glitchTicks > 0) glitchTicks--;
        if (age % 400 == 0 && hitsRecent > 0) hitsRecent--;
        if (age % 1200 == 0) { if (meleeHits > 0) meleeHits--; if (rangedHits > 0) rangedHits--; }
    }

    private int cd(int base) { return (int) Math.round(base * scale / pace); }

    /** Выдаёт клиенту текущую анимацию и флаги. */
    private void publish() {
        int a = Anim.NORMAL;
        if (state == State.STAGGERED) a = Anim.NORMAL;
        else if (emerge > 0) a = Anim.EMERGE;
        else if (state == State.CHARGING) a = Anim.CHARGE;
        else if (state == State.DASHING) a = Anim.DASH;
        else if (state == State.LEAPING) a = Anim.LEAP;
        else if (state == State.ROLLING) a = Anim.ROLL;
        else if (state == State.CASTING) a = castKind == AB_ERUPT ? Anim.ERUPT : castKind == AB_CHAOS ? Anim.CHAOS : castKind == AB_GRAB ? Anim.GRAB
                : castKind == AB_SCREAM ? Anim.SCREAM : Anim.POWERUP;
        else if (state == State.SLAMMING) a = Anim.SLAM;
        else if (state == State.HOMING) a = Anim.HOMING;
        else if (state == State.METEOR) a = Anim.METEOR;
        else if (rageIntro > 0) a = Anim.RAGE;
        else if (glitchTicks > 0) a = Anim.GLITCH;
        else if (actionTicks > 0 && atkWindup == 0) a = actionAnim;
        else if (digger.anim != 0) a = digger.anim;
        else if (isTouchingWater() && !isOnGround()) a = Anim.SWIM;
        else if (stalking) a = Anim.STALK;
        if (this.dataTracker.get(ANIM) != a) this.dataTracker.set(ANIM, a);
        int fl = (rageTicks > 0 ? 1 : 0) | (phase << 1);
        if (this.dataTracker.get(FLAGS) != fl) this.dataTracker.set(FLAGS, fl);
    }

    // ============================== ВОСПРИЯТИЕ ==============================

    private double noiseRadius(PlayerEntity p, PlayerProfile prof) {
        if (noiseTimer > 0) return 36;
        if (p.isSneaking()) return 4;
        if (p.isSprinting()) return 30;
        if (p.handSwinging || p.isUsingItem()) return 20;
        if (prof.horizontalSpeed() < 0.01) return 6;
        return 12;
    }

    private double viewDot(PlayerEntity p) {
        Vec3d v = p.getRotationVec(1f);
        Vec3d t = new Vec3d(getX() - p.getX(), getEyeY() - p.getEyeY(), getZ() - p.getZ()).normalize();
        return v.dotProduct(t);
    }

    private boolean canSee(ServerWorld sw, PlayerEntity prey, PlayerProfile prof, double dist) {
        double range = SIGHT_RANGE;
        int light = sw.getLightLevel(prey.getBlockPos());
        range *= 0.45 + 0.55 * (light / 15.0);
        if (prey.isSneaking()) range *= 0.55;
        if (prey.isSprinting()) range *= 1.3;
        if (prey.isInvisible() || prey.hasStatusEffect(StatusEffects.INVISIBILITY)) range *= 0.2;
        if (prey.isSneaking() && prof.horizontalSpeed() < 0.01) range *= 0.7;
        if (mode == Mode.HUNT) range *= 1.25;
        if (dist > range) return false;
        if (dist > 7) {
            Vec3d look = getRotationVec(1f);
            Vec3d to = prey.getEyePos().subtract(getEyePos()).normalize();
            double cos = mode == Mode.HUNT ? -0.25 : (actionAnim == Anim.SCAN && actionTicks > 0 ? -0.2 : 0.35);
            if (look.dotProduct(to) < cos) return false;
        }
        return getVisibilityCache().canSee(prey);
    }

    private void updateSenses(ServerWorld sw, PlayerEntity prey, PlayerProfile prof, double dist) {
        sees = blindTicks == 0 && canSee(sw, prey, prof, dist);
        heard = blindTicks == 0 && !sees && dist <= noiseRadius(prey, prof);
        boolean spottedNow = false;
        if (sees) {
            float gain = (float) (0.9 + (1.0 - Math.min(1.0, dist / SIGHT_RANGE)) * 2.4) * 1.25f * (prey.isSprinting() ? 1.4f : 1f) * (mode == Mode.HUNT ? 1.6f : 1f);
            float before = awareness;
            awareness = Math.min(100f, awareness + gain);
            spottedNow = before < 55f && awareness >= 55f;
            lastKnown = prey.getPos();
            lastVel = prof.vel;
            ticksSinceSeen = 0;
            if (age % 300 == 0) { memory[memIdx] = prey.getPos(); memIdx = (memIdx + 1) % memory.length; }
        } else {
            ticksSinceSeen++;
            if (heard) {
                awareness = Math.min(70f, awareness + 0.9f);
                if (age % 20 == 0) lastKnown = prey.getPos().add((random.nextDouble() - 0.5) * 8, 0, (random.nextDouble() - 0.5) * 8);
            } else {
                float decay = mode == Mode.HUNT ? 0.18f : 0.28f;
                if (mode == Mode.HUNT && lastKnown != null && squaredDistanceTo(lastKnown) < 12) decay *= 3f;   // дошёл до последнего места, а тебя нет
                awareness = Math.max(0f, awareness - decay);
            }
        }
        if (spottedNow && mode != Mode.HUNT) onSpotted(prey, dist);
    }

    /** Впервые увидел игрока: рык (если далеко) -- и охота. */
    private void onSpotted(PlayerEntity prey, double dist) {
        cancelAction();
        say(prey, Lines.SPOT, true);
        if (dist > 12 && !listening && rageTicks == 0) startAction(Anim.ROAR, 26, true);
    }

    private void updateMode(ServerWorld sw, PlayerEntity prey, double dist) {
        Mode old = mode;
        if (awareness >= 55f) mode = Mode.HUNT;
        else if (mode == Mode.HUNT) {
            if (awareness < 30f) beginSearch(prey, true);
        } else if (awareness >= 22f && lastKnown != null && mode == Mode.WANDER) {
            mode = Mode.INVESTIGATE;
            cancelAction();
        } else if (mode == Mode.INVESTIGATE && awareness < 10f) {
            beginSearch(prey, false);
        }
        if (old != mode) { dest = null; ambushPending = false; if (mode == Mode.HUNT) digger.clear(sw); }
    }

    private void beginSearch(PlayerEntity prey, boolean lostChase) {
        mode = Mode.SEARCH;
        searchLeft = 4 + random.nextInt(4);
        dest = null;
        if (lostChase) { say(prey, Lines.LOSTP, true); startAction(random.nextBoolean() ? Anim.CONFUSED : Anim.SCAN, 50 + random.nextInt(30), false); }
    }

    // ============================== РЕЖИМЫ ==============================

    private void tickHunt(ServerWorld sw, PlayerEntity prey, PlayerProfile prof, double dist) {
        boolean raging = rageTicks > 0;
        double aim = sees ? viewDot(prey) : 0;
        if (sees && random.nextInt(250) == 0 && !raging) say(prey, Lines.TAUNT, false);
        if (sees && prey.getHealth() <= 6f && random.nextInt(100) == 0) say(prey, Lines.WEAK, false);

        // СОНАР против крадущихся
        if (strategy == PlayerProfile.Strategy.SONAR && sonarCd == 0 && dist < 50 && !listening) {
            sonarCd = cd(400);
            noiseTimer = 100;
            sw.playSound(null, prey.getBlockPos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.HOSTILE, 1.5f, 0.8f);
            say(prey, Lines.SONAR, false);
        }
        // замирает, пока на него смотрят
        if (WATCH_FREEZE && sees && !raging && dist > 20 && dist < 48 && aim > 0.93
                && (strategy == PlayerProfile.Strategy.HUNTER || strategy == PlayerProfile.Strategy.SONAR)) {
            addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 6, 2, false, false));
            if (watchCd == 0 && random.nextInt(20) == 0) { watchCd = 400; say(prey, Lines.WATCH, true); }
        }

        if (sees) {
            getLookControl().lookAt(prey, 40f, 40f);
            if (!listening) {
                if (useAbilities(sw, prey, prof, dist, aim, raging)) return;
                handleJumps(prey);
            }
            // заходит за спину сам, не дожидаясь, пока его побьют
            if (!listening && glitchCd == 0 && !raging && dist > 8 && dist < 22 && random.nextInt(260) == 0 && teleportBehind(sw, prey)) {
                glitchCd = cd(500); say(prey, Lines.GLITCH, true); return;
            }
            if (!listening && maybeEmote(prey, dist, raging)) return;
            // стелс-подкрадывание к тому, кто крадётся
            stalking = prey.isSneaking() && dist < 26 && !raging && dist > 4;
            if (attackCd == 0 && squaredDistanceTo(prey) <= 6.8) { startAttack(prey); return; }
            double sp = stalking ? 0.9 : (dist > 5 || raging ? 1.3 : 1.05);
            setSprinting(!stalking && dist > 4);
            Vec3d goal = prey.getPos();
            if (!raging && dist > 7 && dist < 34 && PlayerProfile.isRanged(prey.getMainHandStack().getItem())) {   // против лучника -- зигзаг
                if (age % 30 == 0) strafeSign = -strafeSign;
                Vec3d dn = new Vec3d(prey.getX() - getX(), 0, prey.getZ() - getZ()).normalize();
                goal = prey.getPos().add(-dn.z * strafeSign * 7, 0, dn.x * strafeSign * 7);
            }
            travel(sw, goal, sp, true);
        } else {
            setSprinting(false);
            // идёт к предсказанному положению (с упреждением), затем нюхает/слушает
            Vec3d tgt = lastKnown != null ? lastKnown.add(lastVel.multiply(Math.min(ticksSinceSeen, 50))) : prey.getPos();
            if (lastKnown != null && squaredDistanceTo(lastKnown) < 12) {
                int r = random.nextInt(4);
                startAction(r == 0 ? Anim.SNIFF : r == 1 ? Anim.LISTEN : r == 2 ? Anim.TRACK : Anim.SCAN, 30 + random.nextInt(30), true);
                if (random.nextInt(3) == 0) say(prey, r == 0 ? Lines.SNIFF_L : r == 1 ? Lines.LISTEN_L : Lines.SCAN_L, false);
                return;
            }
            travel(sw, tgt, 1.05, true);
        }
        if (digger.anim == Anim.MINE && random.nextInt(90) == 0) say(prey, Lines.MINE_L, false);
        if (digger.anim == Anim.BUILD && random.nextInt(60) == 0) say(prey, Lines.BUILD_L, false);
        if (digger.anim == Anim.PILLAR && random.nextInt(60) == 0) say(prey, Lines.BUILD_L, false);
    }

    private void tickInvestigate(ServerWorld sw, PlayerEntity prey) {
        setSprinting(noiseTimer > 100);
        if (lastKnown == null) { beginSearch(prey, false); return; }
        double d2 = squaredDistanceTo(lastKnown);
        stalking = d2 < 18 * 18 && d2 > 36;
        if (d2 < 16) {
            int r = random.nextInt(3);
            startAction(r == 0 ? Anim.LISTEN : r == 1 ? Anim.SCAN : Anim.SNIFF, 40 + random.nextInt(30), false);
            awareness = Math.max(0f, awareness - 6f);
            if (random.nextInt(3) == 0) say(prey, r == 0 ? Lines.LISTEN_L : r == 1 ? Lines.SCAN_L : Lines.SNIFF_L, false);
            return;
        }
        travel(sw, lastKnown, stalking ? 0.85 : 1.0, true);
        if (digger.anim == Anim.MINE && random.nextInt(90) == 0) say(prey, Lines.MINE_L, false);
        if (age % 100 == 0) awareness = Math.max(0f, awareness - 3f);   // подозрение со временем гаснет
    }

    private void tickSearch(ServerWorld sw, PlayerEntity prey) {
        setSprinting(false);
        if (lastKnown == null) { mode = Mode.WANDER; return; }
        if (dest == null) {
            if (searchLeft-- <= 0) { mode = Mode.WANDER; dest = null; wanderTicks = 0; say(prey, Lines.WANDER_L, false); return; }
            double ang = random.nextDouble() * Math.PI * 2, r = 6 + random.nextDouble() * 14;
            dest = lastKnown.add(Math.cos(ang) * r, 0, Math.sin(ang) * r);
            destTimeout = 400;
        }
        if (destReached() || --destTimeout <= 0 || (noPath && stuckTicks >= 3)) {
            dest = null;
            int r = random.nextInt(6);
            int a = r == 0 ? Anim.SCAN : r == 1 ? Anim.SNIFF : r == 2 ? Anim.TRACK : r == 3 ? Anim.LISTEN : r == 4 ? Anim.CONFUSED : Anim.SCAN;
            startAction(a, 40 + random.nextInt(40), false);
            if (random.nextInt(3) == 0) say(prey, a == Anim.SNIFF ? Lines.SNIFF_L : a == Anim.LISTEN ? Lines.LISTEN_L : a == Anim.CONFUSED ? Lines.CONF_L : Lines.SEARCH, false);
            return;
        }
        travel(sw, dest, 0.9, false);
    }

    private void tickWander(ServerWorld sw, PlayerEntity prey, double dist) {
        setSprinting(false);
        wanderTicks++;
        if (hintCd > 0) hintCd--;
        if (restCd > 0) restCd--;
        if (dest == null) {
            if (idleCd == 0 && random.nextInt(4) == 0 && restCd == 0) {          // отдыхает: сидит на земле
                restCd = 2400 + random.nextInt(2400);
                startAction(Anim.SIT, 160 + random.nextInt(240), false);
                return;
            }
            if (idleCd == 0 && random.nextInt(5) == 0 && ambushSpot(sw)) return;     // идёт в засаду
            pickWanderTarget(sw, prey);
            if (dest == null) { startAction(Anim.SCAN, 40, false); return; }
        }
        if (destReached() || --destTimeout <= 0 || (noPath && stuckTicks >= 3)) {
            dest = null;
            idleCd = 80;
            if (ambushPending) {
                ambushPending = false;
                startAction(Anim.AMBUSH, 200 + random.nextInt(500), false);
                if (random.nextInt(2) == 0) say(prey, Lines.AMBUSH_L, false);
                return;
            }
            if (random.nextInt(5) != 0) {
                int r = random.nextInt(5);
                int a = r == 0 ? Anim.SCAN : r == 1 ? Anim.LISTEN : r == 2 ? Anim.SNIFF : r == 3 ? Anim.TRACK : Anim.CONFUSED;
                startAction(a, 40 + random.nextInt(50), false);
                if (random.nextInt(4) == 0) say(prey, a == Anim.SNIFF ? Lines.SNIFF_L : a == Anim.LISTEN ? Lines.LISTEN_L : a == Anim.SCAN ? Lines.SCAN_L : Lines.WANDER_L, false);
            }
            return;
        }
        if (age % 400 == 0 && random.nextInt(4) == 0) say(prey, Lines.WANDER_L, false);
        travel(sw, dest, 0.8, false);
    }

    private boolean destReached() { return dest != null && squaredDistanceTo(dest) < 6.0; }

    /** Куда бродить: старые места игрока, смутное чутьё на игрока, либо просто в случайную сторону. */
    private void pickWanderTarget(ServerWorld sw, PlayerEntity prey) {
        Vec3d c = null;
        int roll = random.nextInt(100);
        if (hintCd == 0 && roll < 55) {                     // "чутьё": примерное направление на игрока
            hintCd = WANDER_HINT_PERIOD + random.nextInt(600);
            double ang = random.nextDouble() * Math.PI * 2, r = 30 + random.nextDouble() * 25;
            c = prey.getPos().add(Math.cos(ang) * r, 0, Math.sin(ang) * r);
        } else if (roll < 40) {                              // старые места игрока
            Vec3d m = memory[random.nextInt(memory.length)];
            if (m != null) c = m;
        }
        if (c == null) {
            double ang = random.nextDouble() * Math.PI * 2, r = 25 + random.nextDouble() * 45;
            c = getPos().add(Math.cos(ang) * r, 0, Math.sin(ang) * r);
        }
        BlockPos g = findStandable(sw, BlockPos.ofFloored(c.x, getY(), c.z));
        if (g == null || !sw.isChunkLoaded(g)) return;
        dest = Vec3d.ofBottomCenter(g);
        destTimeout = 20 * 40;
    }

    /** Находит тёмное место поблизости и встаёт там "статуей". */
    private boolean ambushSpot(ServerWorld sw) {
        BlockPos sp = findSpot(sw, getBlockPos(), 6, 22, random);
        if (sp == null || sw.getLightLevel(sp) > 7) return false;
        dest = Vec3d.ofBottomCenter(sp);
        destTimeout = 20 * 25;
        ambushPending = true;
        return true;
    }
    private boolean ambushPending;

    // ============================== ДЕЙСТВИЯ-АНИМАЦИИ ==============================

    private void startAction(int anim, int ticks, boolean emote) {
        actionAnim = anim; actionTicks = ticks; actionIsEmote = emote;
        getNavigation().stop();
        digger.clear((ServerWorld) getWorld());
    }

    private void cancelAction() { actionTicks = 0; }

    private void tickAction(PlayerEntity prey, double dist) {
        if (mode == Mode.HUNT && !actionIsEmote && actionAnim != Anim.AMBUSH) { actionTicks = 0; return; }   // заметил -- бросает осмотр
        if (mode == Mode.HUNT && actionAnim == Anim.AMBUSH && dist >= 13) { actionTicks = 0; return; }
        actionTicks--;
        getNavigation().stop();
        setSprinting(false);
        if (actionIsEmote || actionAnim == Anim.ROAR) {
            if (sees) getLookControl().lookAt(prey, 40f, 40f);
            if (dist < 6) actionTicks = 0;                      // игрок подошёл -- прерывает представление
        } else if (actionAnim == Anim.AMBUSH && sees) {
            getLookControl().lookAt(prey, 30f, 30f);
            if (dist < 13 && random.nextInt(8) == 0) {          // прыгнул из засады
                actionTicks = 0; awareness = 100f; mode = Mode.HUNT; leapCd = 0;
                say(prey, Lines.LEAP_L, true);
            }
        }
        if (actionTicks <= 0 && actionAnim == Anim.AMBUSH) { idleCd = 200; }
    }

    private boolean maybeEmote(PlayerEntity prey, double dist, boolean raging) {
        if (raging || emoteCd > 0 || dist < 11 || dist > 42 || random.nextInt(140) != 0) return false;
        emoteCd = 500 + random.nextInt(600);
        int r = random.nextInt(5);
        switch (r) {
            case 0 -> { startAction(Anim.LAUGH, 44, true); say(prey, Lines.LAUGH, true); }
            case 1 -> { startAction(Anim.POINT, 46, true); say(prey, Lines.POINT_L, true); }
            case 2 -> { startAction(Anim.DANCE, 70, true); say(prey, Lines.DANCE_L, true); }
            case 3 -> { startAction(Anim.WAVE, 50, true); say(prey, Lines.WAVE_L, true); }
            default -> { startAction(Anim.CLAP, 54, true); say(prey, Lines.CLAP_L, true); }
        }
        return true;
    }

    // ============================== ДВИЖЕНИЕ ==============================

    /** Идёт к цели по навигации; если пути нет или застрял и dig=true -- ломает/строит напролом. */
    private int pathCd;

    private void travel(ServerWorld sw, Vec3d target, double speed, boolean dig) {
        if (pathCd-- <= 0) {
            Path p = getNavigation().findPathTo(BlockPos.ofFloored(target), 1);
            noPath = p == null || !p.reachesTarget();
            if (p != null && (!noPath || !dig)) getNavigation().startMovingAlong(p, speed);
            pathCd = noPath ? 20 : 8;
        }
        if (age % 10 == 0) {
            double moved = getPos().distanceTo(lastCheckPos);
            lastCheckPos = getPos();
            boolean wanting = squaredDistanceTo(target) > 9.0;
            stuckTicks = (wanting && moved < 0.35 && !digger.hasJobs() && actionTicks == 0) ? stuckTicks + 1 : 0;
        }
        boolean griefing = sw.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING);
        boolean near = squaredDistanceTo(target) < 40.0 * 40.0;
        if (dig && griefing && ((noPath && near) || stuckTicks >= 2 || digger.hasJobs())) {
            getNavigation().stop();
            digger.step(sw, target, speed);
        }
        if (dig && stuckTicks >= 6) {                      // совсем застрял -- "глитч" рядом
            stuckTicks = 0;
            PlayerEntity pr = sw.getClosestPlayer(getX(), getY(), getZ(), 300, true);
            if (pr != null && !teleportBehind(sw, pr)) {
                BlockPos spot = findSpot(sw, pr.getBlockPos(), 5, 12, random);
                if (spot != null) teleportTo(sw, spot);
            }
        }
    }

    /** Если игрок слишком далеко и Sonic долго блуждает -- иногда оказывается на краю его мира (не рядом). */
    private void antiStuckTeleport(ServerWorld sw, PlayerEntity prey, double dist) {
        if (mode == Mode.WANDER && wanderTicks > 20 * 600 && dist > 120 && random.nextInt(400) == 0) {
            BlockPos sp = findSpotHidden(sw, prey.getBlockPos(), prey, 55, 75, random);
            if (sp != null) { teleportTo(sw, sp); wanderTicks = 0; }
        }
    }

    private void handleJumps(PlayerEntity prey) {
        if (isOnGround()) doubleJumpReady = true;
        double dy = prey.getY() - getY();
        double hd = Math.hypot(prey.getX() - getX(), prey.getZ() - getZ());
        if (isOnGround() && dy > 1.1 && hd < 4) jump();
        else if (!isOnGround() && doubleJumpReady && dy > 1.5 && hd < 6 && getVelocity().y < 0.0) {
            Vec3d v = getVelocity();
            setVelocity(v.x, 0.62, v.z);
            velocityModified = true;
            doubleJumpReady = false;
            playSound(SoundEvents.ENTITY_BAT_TAKEOFF, 1f, 1.5f);
        }
    }

    // ============================== БОЙ ==============================

    /** Возвращает true, если способность заняла тик. */
    private boolean useAbilities(ServerWorld sw, PlayerEntity prey, PlayerProfile prof, double dist, double aim, boolean raging) {
        // перекат от стрел
        if (dodgeCd == 0 && dist > 5 && aim > 0.985 && PlayerProfile.isRanged(prey.getMainHandStack().getItem()) && isOnGround()) {
            Vec3d dir = new Vec3d(getX() - prey.getX(), 0, getZ() - prey.getZ()).normalize();
            double sign = random.nextBoolean() ? 1 : -1;
            rollDir = new Vec3d(-dir.z * sign, 0, dir.x * sign);
            state = State.ROLLING; rollTicks = 12;
            dodgeCd = rangedHits >= 3 ? 22 : 34;
            playSound(SoundEvents.ENTITY_BAT_TAKEOFF, 1f, 1.4f);
            say(prey, Lines.DODGE, false);
            if (strategy == PlayerProfile.Strategy.MARKSMAN && glitchCd == 0 && random.nextInt(5) < 2 && teleportBehind(sw, prey)) glitchCd = 300;
            return true;
        }
        // снос столбов
        if (strategy == PlayerProfile.Strategy.AERIAL && aerialCd == 0 && prey.getY() - getY() > 3.5 && dist < 35
                && sw.getGameRules().getBoolean(GameRules.DO_MOB_GRIEFING)) {
            aerialCd = 100;
            BlockPos under = prey.getBlockPos().down();
            if (Digger.canBreak(sw, under)) { sw.breakBlock(under, false, this); say(prey, Lines.AERIAL, false); }
        }
        // тьма
        if (blackoutCd == 0 && dist < 12 && prey.getHealth() > 6f) {
            prey.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 40, 0));
            sw.playSound(null, prey.getBlockPos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.HOSTILE, 1.5f, 0.6f);
            blackoutCd = cd(raging ? 600 : (strategy == PlayerProfile.Strategy.SIEGE ? 500 : 800));
            say(prey, Lines.DARK, false);
        }
        // спецспособности выбирает "мозг"
        if (brain(sw, prey, prof, dist, aim, raging)) return true;
        // прыжок-наскок
        if (leapCd == 0 && dist > 4.5 && dist < 10 && isOnGround() && sees) {
            Vec3d d = prey.getPos().add(0, 0.3, 0).subtract(getPos());
            Vec3d h = new Vec3d(d.x, 0, d.z).normalize();
            setVelocity(h.x * 0.95, 0.55, h.z * 0.95);
            velocityModified = true;
            state = State.LEAPING; leapTicks = 0; leapHit = false;
            leapCd = cd(rageTicks > 0 ? 80 : 150);
            say(prey, Lines.LEAP_L, false);
            return true;
        }
        // Spin Dash
        if (dashCd == 0 && dist > 7 && dist < 24 && isOnGround()) {
            state = State.CHARGING;
            chargeTicks = raging ? 16 : 24;
            sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_PHANTOM_SWOOP, SoundCategory.HOSTILE, 1.2f, 0.5f);
            say(prey, Lines.DASH, false);
            return true;
        }
        if (raging && glitchCd == 0 && dist > 7 && dist < 22 && teleportBehind(sw, prey)) { glitchCd = cd(700); say(prey, Lines.GLITCH, true); }
        return false;
    }

    private void startAttack(PlayerEntity prey) {
        int[] seq = {Anim.ATK_SLASH_R, Anim.ATK_SLASH_L, Anim.ATK_CROSS};
        int kind = combo < 3 ? seq[combo] : new int[]{Anim.ATK_SMASH, Anim.ATK_KICK, Anim.ATK_BITE}[random.nextInt(3)];
        combo = combo >= 3 ? 0 : combo + 1;
        comboTimer = 60;
        atkPendingKind = kind;
        atkWindup = kind == Anim.ATK_SMASH ? 8 : 5;
        atkSeq = (atkSeq + 1) % 900;
        this.dataTracker.set(ATK, kind * 1000 + atkSeq + 1);
        getNavigation().stop();
        getLookControl().lookAt(prey, 60f, 60f);
        int base = kind == Anim.ATK_SMASH ? 34 : 18;
        attackCd = (int) Math.round((rageTicks > 0 ? base * 0.65 : base) / pace);
    }

    private void tickWindup(ServerWorld sw, PlayerEntity prey) {
        getNavigation().stop();
        getLookControl().lookAt(prey, 60f, 60f);
        if (--atkWindup > 0) return;
        if (squaredDistanceTo(prey) <= 10.0) {
            double dmg = getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE);
            double mult = switch (atkPendingKind) { case Anim.ATK_CROSS -> 1.25; case Anim.ATK_SMASH -> 1.5; case Anim.ATK_BITE -> 1.1; default -> 1.0; };
            if (prey.damage(getDamageSources().mobAttack(this), (float) (dmg * mult))) {
                double kb = atkPendingKind == Anim.ATK_SMASH ? 1.0 : atkPendingKind == Anim.ATK_KICK ? 1.1 : 0.4;
                prey.takeKnockback(kb, getX() - prey.getX(), getZ() - prey.getZ());
                if (atkPendingKind == Anim.ATK_KICK) { prey.addVelocity(0, 0.35, 0); prey.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 60, 0)); }
                if (atkPendingKind == Anim.ATK_SMASH) prey.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1));
                if (atkPendingKind == Anim.ATK_BITE) prey.addStatusEffect(new StatusEffectInstance(StatusEffects.WEAKNESS, 100, 0));
                hitsRecent = Math.min(8, hitsRecent + 1);
                sw.playSound(null, prey.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1f, atkPendingKind == Anim.ATK_SMASH ? 0.5f : 0.8f);
                if (random.nextInt(4) == 0) say(prey, Lines.HIT, false);
            }
        } else {
            sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP, SoundCategory.HOSTILE, 1f, 0.7f);
        }
    }

    private void tickCharge(ServerWorld sw, PlayerEntity prey, PlayerProfile prof) {
        getNavigation().stop();
        getLookControl().lookAt(prey, 60f, 60f);
        setVelocity(0, getVelocity().y, 0);
        sw.spawnParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.6, getZ(), 6, 0.4, 0.5, 0.4, 0.15);
        if (--chargeTicks <= 0) {
            double lead = Math.min(14, distanceTo(prey) / 0.6);
            Vec3d v = prof.vel;
            Vec3d target = new Vec3d(prey.getX() + v.x * lead, prey.getY() + 0.5, prey.getZ() + v.z * lead);
            dashDir = target.subtract(getPos()).normalize();
            dashTicks = 14;
            dashHit = false;
            state = State.DASHING;
            sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_ENDER_DRAGON_FLAP, SoundCategory.HOSTILE, 1.5f, 1.6f);
        }
    }

    private void tickDash(ServerWorld sw, PlayerEntity prey) {
        Vec3d v = getVelocity();
        double vy = (isOnGround() && dashDir.y > 0.25) ? 0.55 : v.y;
        setVelocity(dashDir.x * DASH_SPEED, vy, dashDir.z * DASH_SPEED);
        velocityModified = true;
        sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.3, getZ(), 3, 0.2, 0.2, 0.2, 0.02);
        if (!dashHit && getBoundingBox().expand(0.6).intersects(prey.getBoundingBox())) {
            dashHit = true;
            hitsRecent = Math.min(8, hitsRecent + 2);
            prey.damage(getDamageSources().mobAttack(this), (float) (getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * DASH_DMG_MULT));
            prey.takeKnockback(0.9, -dashDir.x, -dashDir.z);
            sw.playSound(null, prey.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1f, 0.6f);
        }
        if (dashHit || --dashTicks <= 0 || horizontalCollision) {
            state = State.FREE;
            int base = rageTicks > 0 ? 180 : (strategy == PlayerProfile.Strategy.INTERCEPTOR ? 220 : 300);
            dashCd = cd(base);
            setVelocity(getVelocity().multiply(0.2, 1, 0.2));
        }
    }

    private void tickLeap(ServerWorld sw, PlayerEntity prey) {
        leapTicks++;
        getLookControl().lookAt(prey, 60f, 60f);
        if (!leapHit && getBoundingBox().expand(0.5).intersects(prey.getBoundingBox())) {
            leapHit = true;
            prey.damage(getDamageSources().mobAttack(this), (float) (getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * 1.2));
            prey.takeKnockback(0.8, getX() - prey.getX(), getZ() - prey.getZ());
            sw.playSound(null, prey.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1f, 0.7f);
        }
        if ((leapTicks > 4 && isOnGround()) || leapTicks > 24) { state = State.FREE; attackCd = Math.max(attackCd, 8); }
    }

    private void tickRoll() {
        setVelocity(rollDir.x * 0.6, getVelocity().y, rollDir.z * 0.6);
        velocityModified = true;
        if (--rollTicks <= 0) state = State.FREE;
    }

    // ----- ЯРОСТЬ (редкая) -----
    private void updateRage(PlayerEntity prey) {
        if (rageTicks > 0) {
            if (rageEvent != null && getWorld() instanceof ServerWorld rsw) {
                rageTicks = Math.max(1, Math.min(RageEvent.MAX_TICKS, rageTicks + rageEvent.tick(rsw, rageTicks, rageIntro == 0)));
            }
            if (--rageTicks <= 0) endRage();
            return;
        }
        if (rageCd == 0 && mode == Mode.HUNT && sees && getHealth() < getMaxHealth() * 0.45f && random.nextInt(120) == 0) startRage(prey, RAGE_TICKS);
    }

    private void endRage() {
        applyRageModifiers(false);
        if (rageEvent != null) {
            PlayerEntity p = rageEvent.target();
            rageEvent.finish();
            rageEvent = null;
            if (p != null && p.isAlive()) say(p, Lines.RAGE_END, true);
        }
    }

    /** QTE пройден: он на миг оглушён. */
    public void qteSuccess(PlayerEntity p) {
        addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 50, 3, false, false));
        attackCd = Math.max(attackCd, 50);
        say(p, Lines.QTE_OK, true);
    }

    /** QTE провален: удар, он оказывается за спиной и атакует. */
    public void qtePunish(PlayerEntity p) {
        if (!(getWorld() instanceof ServerWorld sw)) return;
        p.damage(getDamageSources().mobAttack(this), (float) Math.max(6.0, getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * 1.5));
        p.takeKnockback(0.8, getX() - p.getX(), getZ() - p.getZ());
        if (state == State.FREE) teleportBehind(sw, p);
        attackCd = 0; combo = 0;
        say(p, Lines.QTE_FAIL, true);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (rageEvent != null) { rageEvent.finish(); rageEvent = null; }
        super.remove(reason);
    }

    /** После каждого поражения он сильнее: +25 здоровья и +0.5 урона (максимум 5 раз). */
    private void applyDefeatScaling(int defeats) {
        int d = Math.min(5, Math.max(0, defeats));
        EntityAttributeInstance hp = getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH);
        EntityAttributeInstance dm = getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        if (hp == null || dm == null) return;
        hp.removeModifier(DEFEAT_ID);
        dm.removeModifier(DEFEAT_ID);
        if (d > 0) {
            hp.addPersistentModifier(new EntityAttributeModifier(DEFEAT_ID, "sonic_defeat_hp", 25.0 * d, EntityAttributeModifier.Operation.ADDITION));
            dm.addPersistentModifier(new EntityAttributeModifier(DEFEAT_ID, "sonic_defeat_dmg", 0.5 * d, EntityAttributeModifier.Operation.ADDITION));
        }
    }

    /** Дымовая бомба: теряет игрока, ослеплён на 8 секунд, потом ищет не там. */
    public void loseTrack() {
        blindTicks = 160;
        awareness = 0f;
        if (lastKnown != null) lastKnown = lastKnown.add((random.nextDouble() - 0.5) * 50, 0, (random.nextDouble() - 0.5) * 50);
        mode = Mode.SEARCH;
        searchLeft = 5;
        dest = null;
        if (state == State.FREE) cancelAction();
    }

    /** Мини-игры: он точно знает, где ты. */
    public void forceHunt(PlayerEntity p) {
        if (state == State.STAGGERED || emerge > 0) return;
        awareness = 100f; lastKnown = p.getPos(); ticksSinceSeen = 0; blindTicks = 0;
        if (mode != Mode.HUNT) { mode = Mode.HUNT; dest = null; }
    }

    private void applyRageModifiers(boolean on) {
        EntityAttributeInstance spd = getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
        EntityAttributeInstance dmg = getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
        if (spd == null || dmg == null) return;
        spd.removeModifier(RAGE_ID);
        dmg.removeModifier(RAGE_ID);
        if (on) {
            spd.addTemporaryModifier(new EntityAttributeModifier(RAGE_ID, "sonic_rage_speed", RAGE_BOOST, EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
            dmg.addTemporaryModifier(new EntityAttributeModifier(RAGE_ID, "sonic_rage_dmg", RAGE_BOOST, EntityAttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    // ----- ОГЛУШЕНИЕ = ВРЕМЕННАЯ ПОБЕДА (с наградами) -----
    @Override
    public boolean damage(DamageSource source, float amount) {
        if (getWorld().isClient) return super.damage(source, amount);
        if (state == State.STAGGERED) return false;
        if (emerge > 0) return false;
        // уворачивается от части ударов в ближнем бою (чем чаще бьют -- тем чаще уворот)
        if (state == State.FREE && atkWindup == 0 && meleeDodgeCd == 0 && !source.isIn(DamageTypeTags.IS_PROJECTILE)
                && !source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) && source.getAttacker() instanceof PlayerEntity atk0
                && random.nextInt(100) < 15 + Math.min(20, meleeHits * 3)) {
            meleeDodgeCd = 80;
            Vec3d dir = new Vec3d(getX() - atk0.getX(), 0, getZ() - atk0.getZ()).normalize();
            double sg = random.nextBoolean() ? 1 : -1;
            rollDir = new Vec3d(-dir.z * sg, 0, dir.x * sg);
            state = State.ROLLING; rollTicks = 10;
            playSound(SoundEvents.ENTITY_BAT_TAKEOFF, 1f, 1.5f);
            return false;
        }
        lastHurtAge = age;

        if (!source.isIn(DamageTypeTags.BYPASSES_INVULNERABILITY) && amount >= getHealth()) {
            amount = Math.max(getHealth() - 1f, 0.01f);
        }
        boolean hit = super.damage(source, amount);
        if (hit && state == State.CASTING && castKind != CAST_POWER && castTotal - castTicks > 2 && amount >= (castKind == AB_CHAOS ? 6f : 3f)) {
            interruptCast(source.getAttacker() instanceof PlayerEntity pa ? pa : null);
        }
        if (hit && source.getAttacker() instanceof PlayerEntity hurtBy) {
            MiniGames.sonicHurt(hurtBy, amount);
            if (rageEvent != null) rageEvent.onHit(hurtBy);
            if (source.isIn(DamageTypeTags.IS_PROJECTILE)) rangedHits = Math.min(8, rangedHits + 1);
            else meleeHits = Math.min(8, meleeHits + 1);
            // его ударили -- он сразу знает, где ты
            awareness = 100f; lastKnown = hurtBy.getPos(); ticksSinceSeen = 0; mode = Mode.HUNT;
            if (actionTicks > 0 && actionAnim != Anim.EMERGE) cancelAction();
            if (meleeHits >= 4 && glitchCd == 0 && state == State.FREE && getWorld() instanceof ServerWorld sw2) {
                if (teleportBehind(sw2, hurtBy)) { glitchCd = 300; meleeHits = 2; say(hurtBy, Lines.GLITCH, true); }
            }
            if (!saidLow && getHealth() <= getMaxHealth() * 0.35f) { saidLow = true; say(hurtBy, Lines.LOWHP, true); }
            else if (random.nextInt(5) == 0) say(hurtBy, Lines.HURT, false);
        }
        if (hit && getHealth() <= getMaxHealth() * 0.25f && getWorld() instanceof ServerWorld sw) {
            PlayerEntity atk = source.getAttacker() instanceof PlayerEntity pe ? pe : null;
            enterStagger(sw, atk, true, STAGGER_TICKS);
        }
        return hit;
    }

    private void enterStagger(ServerWorld sw, PlayerEntity attacker, boolean drops, int ticks) {
        state = State.STAGGERED;
        saidLow = false;
        staggerTicks = ticks;
        getNavigation().stop();
        digger.clear(sw);
        endRage();
        rageTicks = 0; rageIntro = 0; atkWindup = 0; actionTicks = 0;
        castKind = -1; abUsed = -1; spikes.clear(); homingLeft = 0;
        PlayerEntity p = attacker != null ? attacker : sw.getClosestPlayer(getX(), getY(), getZ(), 300, true);
        Vec3d where = getPos();
        if (p != null) {
            if (drops) {
                PlayerProfile f = PlayerProfile.get(p);
                f.defeats++;
                Loot.give(p, Math.min(3, 1 + f.defeats / 2), where);
            }
            BlockPos spot = findSpot(sw, p.getBlockPos(), 38, 44, random);
            if (spot != null) teleportTo(sw, spot);
            say(p, Lines.STAGGER, true);
        }
        setInvisible(true);
    }

    private void tickStagger(ServerWorld sw) {
        getNavigation().stop();
        if (--staggerTicks <= 0) {
            setInvisible(false);
            PlayerEntity back0 = sw.getClosestPlayer(getX(), getY(), getZ(), 300, true);
            applyDefeatScaling(back0 != null ? PlayerProfile.get(back0).defeats : 0);
            setHealth((float) (getMaxHealth() * 0.6));
            phase = phaseNow();
            state = State.FREE;
            mode = Mode.WANDER;               // возвращается и сначала ищет, а не знает, где ты
            awareness = 0f; dest = null; wanderTicks = 0;
            dashCd = 100;
            emerge = 32;
            PlayerEntity back = sw.getClosestPlayer(getX(), getY(), getZ(), 300, true);
            if (back != null) say(back, Lines.BACK, true);
        }
    }

    // ============================== СПЕЦСПОСОБНОСТИ (v5) ==============================
    private static final int AB_SLAM = 0, AB_ERUPT = 1, AB_CHAOS = 2, AB_GRAB = 3, AB_SCREAM = 4, AB_HOMING = 5, AB_METEOR = 6, CAST_POWER = 7;
    private static final int[] AB_BASE_CD = {260, 340, 1100, 520, 480, 420, 700};
    private static final int[] AB_UNLOCK = {0, 0, 2, 1, 0, 0, 1};       // с какой фазы (0/1/2 -- по здоровью 100/66/33%) способность доступна
    private final int[] abCd = new int[7];
    private final float[] abW = {1f, 1f, 1f, 1f, 1f, 1f, 1f};           // выученные веса: что попадает -- используется чаще
    private final int[] abLast = new int[7];
    private int abGap = 100, abUsed = -1, phase, lastAb = -1;
    private boolean abHit, homingHit;
    private int castKind = -1, castTicks, castTotal;
    private int slamStage, slamTicks, homingLeft, homingTicks, homingPause, meteorStage, meteorTicks, strafeSign = 1;
    private Vec3d castTarget = Vec3d.ZERO;
    private final List<double[]> spikes = new ArrayList<>();

    public int getPhase() { return (this.dataTracker.get(FLAGS) >> 1) & 3; }

    private int phaseNow() {
        float r = getHealth() / getMaxHealth();
        return r <= 0.33f ? 2 : r <= 0.66f ? 1 : 0;
    }

    private float abDamage(double mult) { return (float) (getAttributeValue(EntityAttributes.GENERIC_ATTACK_DAMAGE) * mult); }

    private List<ServerPlayerEntity> playersNear(ServerWorld sw, Vec3d c, double r) {
        return sw.getPlayers(pl -> pl.isAlive() && !pl.isSpectator() && pl.squaredDistanceTo(c) <= r * r);
    }

    /**
     * "МОЗГ": на каждой паузе оценивает все доступные способности по обстановке (щит, лук, элитры, вода, высота,
     * неподвижность, слабое здоровье игрока и своё) и выбирает лучшую. Учитывает кулдауны, усталость от повторов
     * и ВЫУЧЕННЫЙ вес: что попадало -- применяется чаще, что промахивалось -- реже.
     */
    private boolean brain(ServerWorld sw, PlayerEntity prey, PlayerProfile prof, double dist, double aim, boolean raging) {
        if (abGap > 0 || (age + getId()) % 5 != 0 || dist > 38 || !sees) return false;
        double dy = prey.getY() - getY();
        boolean shield = prey.isBlocking() || prey.getOffHandStack().isOf(Items.SHIELD) || prey.getMainHandStack().isOf(Items.SHIELD);
        boolean ranged = PlayerProfile.isRanged(prey.getMainHandStack().getItem());
        boolean flying = prey.isFallFlying(), water = prey.isTouchingWater();
        double spd = prof.horizontalSpeed();
        boolean still = spd < 0.02, fast = spd > 0.18, weak = prey.getHealth() <= 7f, hurt = getHealth() < getMaxHealth() * 0.4f;
        boolean los = getVisibilityCache().canSee(prey);
        double best = 0.9;
        int pick = -1;
        for (int i = 0; i < 7; i++) {
            if (abCd[i] > 0 || phase < AB_UNLOCK[i]) continue;
            double s = 0;
            if (i == AB_SLAM) {
                if (dist >= 2 && dist <= 9 && Math.abs(dy) < 2.5 && isOnGround())
                    s = 1.2 + (shield ? 0.6 : 0) + (still ? 0.4 : 0) + (weak ? 0.3 : 0) + (dist < 3.5 ? 0.4 : 0);
            } else if (i == AB_ERUPT) {
                if (dist >= 5 && dist <= 28 && los && Math.abs(dy) < 4)
                    s = 1.0 + (fast ? 0.5 : 0) + (ranged ? 0.3 : 0) + (still ? 0.2 : 0);
            } else if (i == AB_CHAOS) {
                if (dist >= 6 && dist <= 30 && los)
                    s = 0.8 + (ranged ? 0.7 : 0) + (shield ? 0.5 : 0) + (hurt ? 0.6 : 0) + (flying ? 0.4 : 0);
            } else if (i == AB_GRAB) {
                if (dist >= 5 && dist <= 18 && los)
                    s = 0.9 + (shield ? 0.9 : 0) + (water ? 0.5 : 0) + (flying ? 0.8 : 0) + (dy > 3 ? 0.8 : 0) + (ranged ? 0.4 : 0);
            } else if (i == AB_SCREAM) {
                if (dist >= 2 && dist <= 14 && los)
                    s = 1.0 + (shield ? 0.2 : 0) + (hurt ? 0.7 : 0) + (dist < 5 ? 0.5 : 0);
            } else if (i == AB_HOMING) {
                if (dist >= 6 && dist <= 24 && los)
                    s = 1.1 + (ranged ? 0.5 : 0) + (weak ? 0.7 : 0) + (still ? 0.2 : 0);
            } else if (i == AB_METEOR) {
                if (dist >= 10 && dist <= 34)
                    s = 0.8 + (dy > 3 ? 1.0 : 0) + (still ? 0.6 : 0) + (ranged ? 0.4 : 0) - (shield ? 0.2 : 0);
            }
            if (s <= 0) continue;
            s *= abW[i];
            if (age - abLast[i] < 400) s *= 0.65;
            if (i == lastAb) s *= 0.5;
            s += random.nextDouble() * 0.45;
            if (s > best) { best = s; pick = i; }
        }
        if (pick < 0) return false;
        int chance = raging ? 70 : 40 + phase * 12;
        if (random.nextInt(100) >= chance) return false;
        return startAbility(sw, prey, prof, pick, dist);
    }

    private boolean startAbility(ServerWorld sw, PlayerEntity prey, PlayerProfile prof, int ab, double dist) {
        abUsed = ab; abHit = false; lastAb = ab; abLast[ab] = age;
        double pf = phase >= 2 ? 0.7 : phase == 1 ? 0.85 : 1.0;
        abCd[ab] = cd((int) (AB_BASE_CD[ab] * pf));
        abGap = cd(phase >= 2 ? 50 : 80);
        cancelAction();
        getNavigation().stop();
        digger.clear(sw);
        switch (ab) {
            case AB_SLAM -> {
                Vec3d h = new Vec3d(prey.getX() - getX(), 0, prey.getZ() - getZ()).normalize().multiply(Math.min(0.5, dist * 0.08));
                setVelocity(h.x, 0.95, h.z);
                velocityModified = true;
                state = State.SLAMMING; slamStage = 0; slamTicks = 0;
                playSound(SoundEvents.ENTITY_BAT_TAKEOFF, 1f, 0.7f);
                say(prey, Lines.SLAM_L, false);
            }
            case AB_ERUPT -> {
                beginCast(AB_ERUPT, 22);
                sw.playSound(null, getBlockPos(), SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.HOSTILE, 1.2f, 0.5f);
                say(prey, Lines.ERUPT_L, false);
            }
            case AB_CHAOS -> {
                beginCast(AB_CHAOS, 30);
                sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.HOSTILE, 1.6f, 0.9f);
                say(prey, Lines.CHAOS_L, true);
            }
            case AB_GRAB -> {
                beginCast(AB_GRAB, 30);
                sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.HOSTILE, 1.0f, 1.4f);
                say(prey, Lines.GRAB_L, false);
            }
            case AB_SCREAM -> {
                beginCast(AB_SCREAM, 26);
                sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_WARDEN_SONIC_CHARGE, SoundCategory.HOSTILE, 1.4f, 0.7f);
                say(prey, Lines.SCREAM_L, true);
            }
            case AB_HOMING -> {
                state = State.HOMING;
                homingLeft = phase >= 2 ? 4 : 3; homingTicks = 0; homingPause = 0; homingHit = false;
                homingAim(sw, prey, prof);
                say(prey, Lines.HOMING_L, false);
            }
            case AB_METEOR -> {
                Vec3d h = new Vec3d(prey.getX() - getX(), 0, prey.getZ() - getZ()).normalize().multiply(0.15);
                setVelocity(h.x, 1.55, h.z);
                velocityModified = true;
                state = State.METEOR; meteorStage = 0; meteorTicks = 0;
                castTarget = prey.getPos();
                sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_ENDER_DRAGON_FLAP, SoundCategory.HOSTILE, 1.5f, 0.6f);
                say(prey, Lines.METEOR_L, true);
            }
            default -> { }
        }
        return true;
    }

    private void beginCast(int kind, int total) {
        state = State.CASTING;
        castKind = kind; castTotal = total; castTicks = total;
        getNavigation().stop();
    }

    private void tickCast(ServerWorld sw, PlayerEntity prey, PlayerProfile prof) {
        getNavigation().stop();
        Vec3d v = getVelocity();
        setVelocity(0, v.y, 0);
        if (castKind != CAST_POWER) getLookControl().lookAt(prey, 60f, 60f);
        int el = castTotal - castTicks;
        switch (castKind) {
            case AB_ERUPT -> { if (el % 3 == 0) sw.spawnParticles(ParticleTypes.END_ROD, getX(), getY() + 0.3, getZ(), 6, 0.6, 0.1, 0.6, 0.04); }
            case AB_CHAOS -> {
                sw.spawnParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 8, 0.5, 0.8, 0.5, 0.2);
                if (el == 22) sw.spawnParticles(ParticleTypes.FLASH, getX(), getY() + 1.2, getZ(), 1, 0, 0, 0, 0);
            }
            case AB_GRAB -> {
                if (el == 1 && !getVisibilityCache().canSee(prey)) { interruptCast(null); return; }    // нужен прямой взгляд
                Vec3d to = prey.getPos().add(0, 0.8, 0).subtract(getPos().add(0, 1.2, 0));
                double len = to.length();
                if (len > 1e-3 && len < 22) {
                    Vec3d n = to.normalize();
                    for (double k = 1; k < len; k += 1.6) sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + n.x * k, getY() + 1.2 + n.y * k, getZ() + n.z * k, 1, 0.03, 0.03, 0.03, 0.0);
                }
                if (el >= 14) {                                   // сама тяга
                    Vec3d pull = getPos().add(0, 0.6, 0).subtract(prey.getPos());
                    if (pull.lengthSquared() > 4.0) {
                        double k = prey.isBlocking() ? 0.12 : prey.isSneaking() ? 0.18 : 0.4;      // щит и приседание ослабляют тягу
                        Vec3d pv = pull.normalize().multiply(k);
                        prey.setVelocity(prey.getVelocity().multiply(0.55).add(pv.x, pv.y * 0.6 + 0.04, pv.z));
                        prey.velocityModified = true;
                    }
                }
            }
            case AB_SCREAM -> { if (el > 8 && el % 2 == 0) sw.spawnParticles(ParticleTypes.CLOUD, getX(), getEyeY(), getZ(), 4, 0.4, 0.3, 0.4, 0.05); }
            case CAST_POWER -> {
                double a = el * 0.55;
                for (int i = 0; i < 3; i++) sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(a + i * 2.09) * 1.2, getY() + el * 0.04, getZ() + Math.sin(a + i * 2.09) * 1.2, 1, 0, 0.05, 0, 0.02);
                if (el == 26) sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.HOSTILE, 2f, 0.6f);
            }
            default -> { }
        }
        if (--castTicks <= 0) finishCast(sw, prey, prof);
    }

    private void finishCast(ServerWorld sw, PlayerEntity prey, PlayerProfile prof) {
        int kind = castKind;
        castKind = -1;
        state = State.FREE;
        switch (kind) {
            case AB_ERUPT -> eruptWave(sw, prey, prof);
            case AB_CHAOS -> chaosFreeze(sw, prey);
            case AB_GRAB -> {
                if (squaredDistanceTo(prey) < 14) {
                    if (prey.damage(getDamageSources().mobAttack(this), abDamage(1.3))) {
                        abHit = true;
                        prey.takeKnockback(0.6, getX() - prey.getX(), getZ() - prey.getZ());
                        prey.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 50, 1));
                        sw.playSound(null, prey.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1f, 0.5f);
                    }
                }
            }
            case AB_SCREAM -> screamBlast(sw);
            case CAST_POWER -> powerupBurst(sw, prey);
            default -> { }
        }
        if (kind != AB_ERUPT) endAb(prey);
        attackCd = Math.max(attackCd, 10);
    }

    /** Волна кристаллов идёт от него к игроку (с упреждением), в поздних фазах -- с боковыми рядами. */
    private void eruptWave(ServerWorld sw, PlayerEntity prey, PlayerProfile prof) {
        Vec3d aimAt = prey.getPos().add(prof.vel.multiply(10));
        Vec3d dir = new Vec3d(aimAt.x - getX(), 0, aimAt.z - getZ());
        if (dir.lengthSquared() < 1e-4) return;
        dir = dir.normalize();
        double reach = Math.min(30, Math.hypot(prey.getX() - getX(), prey.getZ() - getZ()) + 6);
        int n = (int) (reach / 2.0);
        for (int i = 1; i <= n; i++) {
            addSpike(sw, getX() + dir.x * i * 2.0, getZ() + dir.z * i * 2.0, age + 12 + i * 3);
            if (phase >= 1 && i % 3 == 0) {
                addSpike(sw, getX() + dir.x * i * 2.0 - dir.z * 2.4, getZ() + dir.z * i * 2.0 + dir.x * 2.4, age + 14 + i * 3);
                addSpike(sw, getX() + dir.x * i * 2.0 + dir.z * 2.4, getZ() + dir.z * i * 2.0 - dir.x * 2.4, age + 14 + i * 3);
            }
        }
    }

    private void addSpike(ServerWorld sw, double x, double z, int trigger) {
        BlockPos g = findStandable(sw, BlockPos.ofFloored(x, getY(), z));
        if (g != null) spikes.add(new double[]{x, g.getY(), z, trigger});
    }

    private void tickSpikes(ServerWorld sw) {
        if (spikes.isEmpty()) return;
        for (int i = spikes.size() - 1; i >= 0; i--) {
            double[] s = spikes.get(i);
            int left = (int) (s[3] - age);
            if (left > 0) {
                if (left <= 12 && left % 3 == 0) sw.spawnParticles(ParticleTypes.CRIT, s[0], s[1] + 0.15, s[2], 4, 0.3, 0.02, 0.3, 0.02);
                continue;
            }
            sw.spawnParticles(ParticleTypes.END_ROD, s[0], s[1] + 0.8, s[2], 18, 0.25, 0.9, 0.25, 0.12);
            sw.spawnParticles(ParticleTypes.CRIT, s[0], s[1] + 0.6, s[2], 14, 0.3, 0.6, 0.3, 0.3);
            sw.playSound(null, BlockPos.ofFloored(s[0], s[1], s[2]), SoundEvents.BLOCK_AMETHYST_CLUSTER_BREAK, SoundCategory.HOSTILE, 1.1f, 0.8f + random.nextFloat() * 0.4f);
            for (ServerPlayerEntity pl : playersNear(sw, new Vec3d(s[0], s[1], s[2]), 3.5)) {
                if (Math.abs(pl.getY() - s[1]) > 2.6 || Math.hypot(pl.getX() - s[0], pl.getZ() - s[2]) > 1.4) continue;
                if (pl.damage(getDamageSources().mobAttack(this), abDamage(0.9))) {
                    pl.addVelocity(0, 0.6, 0);
                    pl.velocityModified = true;
                    pl.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 0));
                    abHit = true;
                }
            }
            spikes.remove(i);
        }
        if (spikes.isEmpty() && abUsed == AB_ERUPT) endAb(sw.getClosestPlayer(getX(), getY(), getZ(), 80, true));
    }

    /** Chaos Control: игрок замирает, а Sonic оказывается за спиной и бьёт серией. Щит сокращает заморозку. */
    private void chaosFreeze(ServerWorld sw, PlayerEntity prey) {
        sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, SoundCategory.HOSTILE, 0.8f, 1.6f);
        for (ServerPlayerEntity pl : playersNear(sw, getPos(), 40)) {
            boolean g = pl.isBlocking();
            pl.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, g ? 10 : 28, 6, false, true));
            pl.addStatusEffect(new StatusEffectInstance(StatusEffects.JUMP_BOOST, g ? 10 : 28, 128, false, false));
            if (!g) pl.addStatusEffect(new StatusEffectInstance(StatusEffects.MINING_FATIGUE, 40, 2, false, false));
            abHit = true;
        }
        addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 2, false, false));
        if (teleportBehind(sw, prey)) glitchCd = cd(300);
        attackCd = 0;
        combo = 0;
    }

    /** Звуковой крик: конус впереди, урон, отбрасывание, тошнота. Щит гасит большую часть. */
    private void screamBlast(ServerWorld sw) {
        Vec3d look = getRotationVec(1f);
        Vec3d lh = new Vec3d(look.x, 0, look.z);
        if (lh.lengthSquared() < 1e-4) return;
        lh = lh.normalize();
        sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.HOSTILE, 2f, 0.7f);
        for (int k = 2; k <= 16; k += 2) sw.spawnParticles(ParticleTypes.SONIC_BOOM, getX() + lh.x * k, getEyeY() - 0.2, getZ() + lh.z * k, 1, 0, 0, 0, 0);
        for (ServerPlayerEntity pl : playersNear(sw, getPos(), 17)) {
            Vec3d t = new Vec3d(pl.getX() - getX(), 0, pl.getZ() - getZ());
            if (t.lengthSquared() < 1e-4 || lh.dotProduct(t.normalize()) < 0.72 || !getVisibilityCache().canSee(pl)) continue;
            boolean g = pl.isBlocking();
            if (pl.damage(getDamageSources().mobAttack(this), abDamage(g ? 0.4 : 0.9))) {
                pl.takeKnockback(g ? 0.5 : 1.3, getX() - pl.getX(), getZ() - pl.getZ());
                pl.addStatusEffect(new StatusEffectInstance(StatusEffects.NAUSEA, g ? 40 : 110, 0));
                abHit = true;
            }
        }
    }

    /** Смена фазы: рывок силы, отбрасывает игрока, лечит немного и сбрасывает половину кулдаунов. */
    private void powerupBurst(ServerWorld sw, PlayerEntity prey) {
        sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.5f, 0.5f);
        for (int i = 0; i < 24; i++) {
            double a = i * Math.PI * 2 / 24;
            sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX() + Math.cos(a) * 2.5, getY() + 0.3, getZ() + Math.sin(a) * 2.5, 2, 0.05, 0.3, 0.05, 0.05);
        }
        for (ServerPlayerEntity pl : playersNear(sw, getPos(), 7)) {
            pl.takeKnockback(1.4, getX() - pl.getX(), getZ() - pl.getZ());
            pl.addVelocity(0, 0.3, 0);
            pl.velocityModified = true;
        }
        heal((float) (getMaxHealth() * 0.08));
        addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 200, phase >= 2 ? 1 : 0, false, false));
        for (int i = 0; i < 7; i++) abCd[i] = abCd[i] / 2;
        abGap = 20;
        say(prey, Lines.POWER_L, true);
    }

    // ----- Падение с ударом по земле: прыгни в момент удара -- волна пройдёт под тобой -----
    private void tickSlam(ServerWorld sw, PlayerEntity prey) {
        slamTicks++;
        getLookControl().lookAt(prey, 60f, 60f);
        Vec3d v = getVelocity();
        if (slamStage == 0) {
            if (v.y <= 0.1 || slamTicks > 16) { slamStage = 1; slamTicks = 0; }
            return;
        }
        if (slamStage == 1) {
            if (slamTicks < 4) { setVelocity(0, 0.0, 0); velocityModified = true; return; }      // зависает перед ударом
            Vec3d h = new Vec3d(prey.getX() - getX(), 0, prey.getZ() - getZ());
            h = h.lengthSquared() > 1e-4 ? h.normalize().multiply(0.25) : Vec3d.ZERO;
            setVelocity(h.x, -1.35, h.z);
            velocityModified = true;
            if (isOnGround() || slamTicks > 30) { shockwave(sw); slamStage = 2; slamTicks = 0; }
            return;
        }
        getNavigation().stop();
        setVelocity(0, v.y, 0);
        if (slamTicks >= 9) { state = State.FREE; attackCd = Math.max(attackCd, 12); endAb(prey); }
    }

    private void shockwave(ServerWorld sw) {
        double radius = 7.0;
        sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.4f, 0.6f);
        sw.spawnParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 2, 0.5, 0.1, 0.5, 0.0);
        for (int i = 0; i < 28; i++) {
            double a = i * Math.PI * 2 / 28;
            for (int r = 1; r <= 3; r++) sw.spawnParticles(ParticleTypes.CLOUD, getX() + Math.cos(a) * r * 2.2, getY() + 0.2, getZ() + Math.sin(a) * r * 2.2, 1, 0.05, 0.05, 0.05, 0.05);
        }
        for (ServerPlayerEntity pl : playersNear(sw, getPos(), radius)) {
            if (!pl.isOnGround() && pl.getY() - getY() > 0.5) continue;                 // в прыжке волна проходит под игроком
            double d = Math.sqrt(pl.squaredDistanceTo(this));
            float dmg = abDamage(Math.max(0.5, 1.3 * (1.0 - d / (radius + 2))));
            if (pl.damage(getDamageSources().mobAttack(this), dmg)) {
                pl.takeKnockback(1.1, getX() - pl.getX(), getZ() - pl.getZ());
                pl.addVelocity(0, 0.45, 0);
                pl.velocityModified = true;
                pl.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 30, 1));
                abHit = true;
            }
        }
    }

    // ----- Хоминг-атака: серия прыжков в игрока; после каждого попадания короткая пауза -----
    private void homingAim(ServerWorld sw, PlayerEntity prey, PlayerProfile prof) {
        double lead = Math.min(8, distanceTo(prey));
        Vec3d target = new Vec3d(prey.getX() + prof.vel.x * lead * 0.5, prey.getY() + 0.9, prey.getZ() + prof.vel.z * lead * 0.5);
        Vec3d d = target.subtract(getPos().add(0, 0.9, 0));
        if (d.lengthSquared() < 1e-4) return;
        Vec3d n = d.normalize();
        setVelocity(n.x * 1.0, n.y * 0.9 + 0.12, n.z * 1.0);
        velocityModified = true;
        sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_ENDER_DRAGON_FLAP, SoundCategory.HOSTILE, 1.2f, 1.7f);
    }

    private void tickHoming(ServerWorld sw, PlayerEntity prey, PlayerProfile prof) {
        homingTicks++;
        getLookControl().lookAt(prey, 60f, 60f);
        if (homingPause > 0) {
            homingPause--;
            Vec3d v = getVelocity();
            setVelocity(v.x * 0.5, Math.max(v.y, 0.0) * 0.9, v.z * 0.5);
            if (homingPause == 0) homingAim(sw, prey, prof);
            return;
        }
        sw.spawnParticles(ParticleTypes.ELECTRIC_SPARK, getX(), getY() + 0.8, getZ(), 4, 0.2, 0.3, 0.2, 0.1);
        if (!homingHit && getBoundingBox().expand(0.45).intersects(prey.getBoundingBox())) {
            homingHit = true;
            if (prey.damage(getDamageSources().mobAttack(this), abDamage(0.8))) {
                abHit = true;
                prey.takeKnockback(0.5, getX() - prey.getX(), getZ() - prey.getZ());
                sw.playSound(null, prey.getBlockPos(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.HOSTILE, 1f, 1.1f);
            }
            Vec3d b = new Vec3d(getX() - prey.getX(), 0, getZ() - prey.getZ());
            b = b.lengthSquared() > 1e-4 ? b.normalize().multiply(0.35) : Vec3d.ZERO;
            setVelocity(b.x, 0.5, b.z);
            velocityModified = true;
        }
        if (homingHit || homingTicks > 16 || horizontalCollision) {
            if (--homingLeft <= 0) { state = State.FREE; attackCd = Math.max(attackCd, 14); endAb(prey); }
            else { homingPause = 6; homingTicks = 0; homingHit = false; }
        }
    }

    // ----- Метеор: прыжок в небо, красный круг на земле (следит ~0,5 с, потом фиксируется), пике в круг -----
    private void tickMeteor(ServerWorld sw, PlayerEntity prey) {
        meteorTicks++;
        Vec3d v = getVelocity();
        if (meteorStage == 0) {
            if (v.y <= 0.05 || meteorTicks > 24) { meteorStage = 1; meteorTicks = 0; }
            return;
        }
        if (meteorStage == 1) {
            setVelocity(0, 0.0, 0);
            velocityModified = true;
            getLookControl().lookAt(prey, 60f, 60f);
            if (meteorTicks < 10) castTarget = prey.getPos();
            if (meteorTicks % 2 == 0) {
                for (int i = 0; i < 20; i++) {
                    double a = i * Math.PI * 2 / 20;
                    sw.spawnParticles(ParticleTypes.FLAME, castTarget.x + Math.cos(a) * 4.5, castTarget.y + 0.1, castTarget.z + Math.sin(a) * 4.5, 1, 0, 0, 0, 0.0);
                }
            }
            if (meteorTicks >= 20) {
                meteorStage = 2; meteorTicks = 0;
                sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_PHANTOM_SWOOP, SoundCategory.HOSTILE, 1.6f, 0.5f);
            }
            return;
        }
        Vec3d d = castTarget.add(0, 0.2, 0).subtract(getPos());
        Vec3d n = d.lengthSquared() > 1e-4 ? d.normalize() : new Vec3d(0, -1, 0);
        setVelocity(n.x * 1.35, n.y * 1.35, n.z * 1.35);
        velocityModified = true;
        sw.spawnParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 1, getZ(), 6, 0.3, 0.4, 0.3, 0.05);
        if (isOnGround() || meteorTicks > 30 || d.lengthSquared() < 2.0) {
            meteorImpact(sw);
            state = State.FREE;
            attackCd = Math.max(attackCd, 14);
            endAb(prey);
        }
    }

    private void meteorImpact(ServerWorld sw) {
        double radius = 5.5;
        sw.playSound(null, getBlockPos(), SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.HOSTILE, 1.8f, 0.5f);
        sw.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + 0.5, getZ(), 1, 0, 0, 0, 0);
        for (ServerPlayerEntity pl : playersNear(sw, getPos(), radius)) {
            double d = Math.sqrt(pl.squaredDistanceTo(this));
            float dmg = abDamage(Math.max(0.4, 1.6 * (1.0 - d / (radius + 2))));
            if (pl.damage(getDamageSources().mobAttack(this), dmg)) {
                pl.takeKnockback(1.2, getX() - pl.getX(), getZ() - pl.getZ());
                pl.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 40, 1));
                abHit = true;
            }
        }
    }

    /** Если сбить его во время каста, способность срывается (и он учится: это было плохое время). */
    private void interruptCast(PlayerEntity by) {
        int k = castKind;
        castKind = -1;
        state = State.FREE;
        if (k >= 0 && k < 7) { abCd[k] = abCd[k] / 2 + 40; abW[k] = Math.max(0.5f, abW[k] * 0.9f); }
        abUsed = -1;
        attackCd = 24;
        if (by != null) say(by, Lines.INTERRUPT_L, true);
    }

    /** Итог применения способности: попала -- вес растёт, мимо -- падает. */
    private void endAb(PlayerEntity prey) {
        if (abUsed < 0) return;
        abW[abUsed] = MathHelper.clamp(abW[abUsed] * (abHit ? 1.12f : 0.93f), 0.5f, 2.0f);
        if (prey != null) {
            if (abHit && random.nextInt(2) == 0) say(prey, Lines.ABHIT_L, false);
            else if (!abHit && random.nextInt(3) == 0) say(prey, Lines.ABMISS_L, false);
        }
        abUsed = -1;
    }

    // ========================= ВСПОМОГАТЕЛЬНОЕ =========================

    private void say(PlayerEntity to, Lines.Cat cat, boolean force) {
        // реплики редкие: обычная -- не чаще раза в 30 с, важная (force) -- не чаще раза в 10 с
        if (force ? sayCd > SAY_GAP - 20 * 10 : sayCd > 0) return;
        sayCd = SAY_GAP;
        String ctx = (cat == Lines.SEE || cat == Lines.TAUNT || cat == Lines.SPOT) && random.nextInt(4) == 0 ? Lines.ctx(to) : null;
        Lines.speak(to, ctx != null ? ctx : cat.pick());
        if (getWorld() instanceof ServerWorld vw) dev.sonicexe.Voice.play(vw, this, cat.voice);
    }

    private boolean teleportBehind(ServerWorld sw, PlayerEntity prey) {
        Vec3d back = prey.getRotationVector().multiply(1, 0, 1).normalize().multiply(-4);
        BlockPos p = findStandable(sw, BlockPos.ofFloored(prey.getPos().add(back)));
        if (p == null) return false;
        teleportTo(sw, p);
        return true;
    }

    private void teleportTo(ServerWorld sw, BlockPos p) {
        glitchTicks = 12;
        sw.spawnParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 30, 0.3, 0.8, 0.3, 0.1);
        refreshPositionAfterTeleport(p.getX() + 0.5, p.getY(), p.getZ() + 0.5);
        getNavigation().stop();
        setVelocity(Vec3d.ZERO);
        sw.spawnParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + 1, getZ(), 30, 0.3, 0.8, 0.3, 0.1);
        sw.playSound(null, p, SoundEvents.ENTITY_ENDERMAN_TELEPORT, SoundCategory.HOSTILE, 1f, 0.5f);
    }

    // ----- поиск мест -----
    /** Тёмное место на кольце вокруг центра. */
    public static BlockPos findSpot(World w, BlockPos center, double minR, double maxR, Random rnd) {
        BlockPos best = null;
        int bestLight = 99;
        for (int i = 0; i < 30; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double r = minR + rnd.nextDouble() * (maxR - minR);
            BlockPos base = center.add((int) (Math.cos(ang) * r), 0, (int) (Math.sin(ang) * r));
            if (!w.isChunkLoaded(base)) continue;
            BlockPos p = findStandable(w, base);
            if (p == null) continue;
            int light = w.getLightLevel(p);
            if (light < bestLight) { bestLight = light; best = p; }
            if (bestLight <= 3) break;
        }
        return best;
    }

    /** Место ВНЕ поля зрения игрока. */
    public static BlockPos findSpotHidden(World w, BlockPos center, PlayerEntity p, double minR, double maxR, Random rnd) {
        BlockPos any = null;
        Vec3d v = p.getRotationVec(1f);
        double vl = Math.hypot(v.x, v.z);
        for (int i = 0; i < 30; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double r = minR + rnd.nextDouble() * (maxR - minR);
            BlockPos base = center.add((int) (Math.cos(ang) * r), 0, (int) (Math.sin(ang) * r));
            if (!w.isChunkLoaded(base)) continue;
            BlockPos sp = findStandable(w, base);
            if (sp == null) continue;
            if (any == null) any = sp;
            double tx = sp.getX() + 0.5 - p.getX(), tz = sp.getZ() + 0.5 - p.getZ();
            double tl = Math.hypot(tx, tz);
            double dot = (vl < 1e-4 || tl < 1e-4) ? -1 : (v.x * tx + v.z * tz) / (vl * tl);
            if (dot < 0.1) return sp;
        }
        return any;
    }

    public static BlockPos findStandable(World w, BlockPos around) {
        for (int dy = 0; dy <= 8; dy++) {
            for (int s : new int[]{1, -1}) {
                BlockPos p = around.up(dy * s);
                if (isStandable(w, p)) return p;
            }
        }
        return null;
    }

    private static boolean isStandable(World w, BlockPos p) {
        return w.getBlockState(p).getCollisionShape(w, p).isEmpty()
                && w.getBlockState(p.up()).getCollisionShape(w, p.up()).isEmpty()
                && w.getFluidState(p).isEmpty()
                && w.getBlockState(p.down()).isSolidBlock(w, p.down());
    }

    // ========================= ПРОЧЕЕ =========================

    @Override public boolean handleFallDamage(float fallDistance, float multiplier, DamageSource source) { return false; }
    @Override public boolean canImmediatelyDespawn(double distanceSquared) { return false; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENTITY_PLAYER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENTITY_ENDERMAN_DEATH; }

    @Override
    public void readCustomDataFromNbt(NbtCompound nbt) {
        super.readCustomDataFromNbt(nbt);
        setInvisible(false);
        state = State.FREE;
        mode = Mode.WANDER;
    }
}
