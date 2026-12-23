package dev.sonicexe;

import dev.sonicexe.entity.SonicExeEntity;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/**
 * Мини-игры (15 штук). Запускаются сами раз в 3-6 минут или командой /sonicexe minigame <тип>.
 * Награды -- через Loot.give(tier): уровни скромные, см. Loot.
 */
public final class MiniGames {
    private MiniGames() {}

    public enum Type {
        RING, ESCAPE, SILENCE,                                                  // классика
        EMERALD, SURVIVE, CHECKPOINTS, BADNIKS, RIDDLE, NO_LOOK,                // новые
        CLIMB, DIG, RUN, RING_RAIN, BLIND, DUEL
    }

    public static final class Game {
        public Type type;
        public int until, need, nextVisit, count, startY, aux, tries;
        public double dist;
        public BlockPos target;
        public Vec3d last;
        public String[] answers;
        public final List<BlockPos> pts = new ArrayList<>();
        public final List<UUID> ents = new ArrayList<>();
    }

    private static final int MIN = 20 * 180, MAX = 20 * 330;
    private static final Map<UUID, Game> GAMES = new HashMap<>();
    private static final Map<UUID, Integer> NEXT = new HashMap<>();
    private static final Random RND = new Random();
    private static final String[] ARROWS = {"\u2B06", "\u2197", "\u27A1", "\u2198", "\u2B07", "\u2199", "\u2B05", "\u2196"};

    // вопрос, затем допустимые ответы (строчными, ё -> е)
    private static final String[][] RIDDLES = {
            {"Зимой и летом одним цветом?", "елка", "ель", "ёлка"},
            {"Без рук, без ног, а ворота открывает?", "ветер"},
            {"Чем больше из неё берёшь, тем больше она становится?", "яма", "дыра"},
            {"Сколько будет 7 умножить на 8?", "56"},
            {"Сколько Изумрудов Хаоса нужно для Супер-Соника?", "7", "семь"},
            {"Какого цвета светятся глаза Sonic.exe?", "красн"},
            {"Что принадлежит тебе, но другие пользуются им чаще, чем ты?", "имя"},
            {"Какой блок нельзя сломать в режиме выживания? (самый нижний слой мира)", "бедрок", "bedrock"},
            {"Из какого блока строят портал в Нижний мир?", "обсидиан"},
            {"Сколько будет 15 + 27?", "42"},
            {"Что тяжелее: килограмм камня или килограмм пуха?", "одинаково", "поровну", "равно"},
            {"Какой моб взрывается рядом с игроком?", "крипер", "creeper"},
            {"Сколько сердец у игрока при полном здоровье?", "10", "десять"},
            {"Сколько будет 9 умножить на 9?", "81"},
            {"Что нельзя съесть на завтрак?", "обед", "ужин"},
            {"Из чего делают факел: палка и...?", "уголь", "древесн"},
    };

    public static void init() {
        ServerMessageEvents.CHAT_MESSAGE.register((msg, sender, params) -> onChat(sender, msg.getSignedContent()));
    }

    public static Game of(PlayerEntity p) { return GAMES.get(p.getUuid()); }
    public static boolean isSilence(PlayerEntity p) { Game g = of(p); return g != null && g.type == Type.SILENCE; }
    public static void forget(UUID id) { GAMES.remove(id); NEXT.remove(id); }

    private static String fmt(int sec) { return (sec / 60) + ":" + String.format("%02d", sec % 60); }
    private static void bar(ServerPlayerEntity p, String s) { p.sendMessage(Text.literal(s), true); }
    private static void info(ServerPlayerEntity p, String s) { p.sendMessage(Text.literal(s), false); }
    private static void schedule(UUID id, int now) { NEXT.put(id, now + MIN + RND.nextInt(MAX - MIN)); }

    // ---------- запуск ----------
    public static void maybeStart(ServerPlayerEntity p, int now) {
        UUID id = p.getUuid();
        Integer nx = NEXT.get(id);
        if (nx == null) { NEXT.put(id, now + MIN); return; }
        if (now >= nx && !GAMES.containsKey(id)) {
            List<Type> types = new ArrayList<>(List.of(Type.values()));
            Collections.shuffle(types);
            for (Type t : types) if (start(p, t)) return;
            NEXT.put(id, now + 600);
        }
    }

    private static void spawnTo(ServerWorld w, Game g, ItemEntity ie) {
        ie.setGlowing(true);
        ie.setNeverDespawn();
        w.spawnEntity(ie);
        g.ents.add(ie.getUuid());
    }

    public static boolean start(ServerPlayerEntity p, Type type) {
        if (GAMES.containsKey(p.getUuid())) return false;
        if (!(p.getWorld() instanceof ServerWorld w)) return false;
        int now = w.getServer().getTicks();
        Game g = new Game();
        g.type = type;
        g.startY = p.getBlockY();
        g.last = p.getPos();
        switch (type) {
            case RING -> {
                for (int i = 0; i < 6; i++) {
                    BlockPos sp = SonicExeEntity.findSpot(w, p.getBlockPos(), 10 + i * 3, 22 + i * 4, w.random);
                    if (sp == null) continue;
                    spawnTo(w, g, new ItemEntity(w, sp.getX() + 0.5, sp.getY() + 0.3, sp.getZ() + 0.5, Loot.ringMg()));
                }
                if (g.ents.size() < 4) { cleanup(w, g); return false; }
                g.need = g.ents.size();
                g.until = now + 20 * 150;
                Lines.speak(p, Lines.pick(Lines.MG_RING));
                info(p, "\u00a76[Мини-игра] Собери " + g.need + " колец за 2:30. Они светятся.");
            }
            case ESCAPE -> {
                BlockPos sp = SonicExeEntity.findSpot(w, p.getBlockPos(), 40, 55, w.random);
                if (sp == null) return false;
                g.target = sp;
                g.until = now + 20 * 180;
                Lines.speak(p, Lines.pick(Lines.MG_ESC));
                info(p, "\u00a7a[Мини-игра] ЗЕЛЁНОЕ КОЛЬЦО! Добеги за 3:00, следуй за стрелкой. Sonic.exe агрессивнее.");
            }
            case SILENCE -> {
                g.until = now + 20 * 45;
                g.nextVisit = now + 100;
                Lines.speak(p, Lines.pick(Lines.MG_SIL));
                info(p, "\u00a77[Мини-игра] ТИШИНА 45 сек: не бегай, не ломай и не ставь блоки. Лучше красться.");
            }
            case EMERALD -> {
                BlockPos sp = SonicExeEntity.findSpot(w, p.getBlockPos(), 55, 75, w.random);
                if (sp == null) return false;
                spawnTo(w, g, new ItemEntity(w, sp.getX() + 0.5, sp.getY() + 0.3, sp.getZ() + 0.5, Loot.emeraldMg()));
                g.target = sp;
                g.until = now + 20 * 240;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a7d[Мини-игра] ИЗУМРУД ХАОСА: найди его (стрелка), подними и продержись 15 секунд. Sonic.exe услышит.");
            }
            case SURVIVE -> {
                g.until = now + 20 * 90;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a7c[Мини-игра] ВЫЖИВИ 90 секунд. Sonic.exe знает, где ты, и быстрее обычного. За хорошее здоровье в конце награда лучше.");
            }
            case CHECKPOINTS -> {
                for (int i = 0; i < 4; i++) {
                    BlockPos sp = SonicExeEntity.findSpot(w, p.getBlockPos(), 22 + i * 6, 34 + i * 8, w.random);
                    if (sp != null) g.pts.add(sp);
                }
                if (g.pts.size() < 4) return false;
                g.until = now + 20 * 220;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a7b[Мини-игра] КОНТРОЛЬНЫЕ ТОЧКИ: пройди 4 точки по порядку за 3:40. Стрелка ведёт к текущей.");
            }
            case BADNIKS -> {
                for (int i = 0; i < 6; i++) {
                    BlockPos sp = SonicExeEntity.findSpot(w, p.getBlockPos(), 8, 18, w.random);
                    if (sp == null) continue;
                    ZombieEntity z = new ZombieEntity(w);
                    z.refreshPositionAndAngles(sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, w.random.nextFloat() * 360f, 0f);
                    z.setCustomName(Text.literal("\u00a7cБадник"));
                    z.setCustomNameVisible(true);
                    z.setGlowing(true);
                    z.setPersistent();
                    z.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 20 * 400, 0, false, false));
                    if (z.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH) != null) z.getAttributeInstance(EntityAttributes.GENERIC_MAX_HEALTH).setBaseValue(10.0);
                    z.setHealth(10f);
                    w.spawnEntity(z);
                    g.ents.add(z.getUuid());
                }
                if (g.ents.size() < 4) { cleanup(w, g); return false; }
                g.need = g.ents.size();
                g.until = now + 20 * 150;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a7c[Мини-игра] БАДНИКИ: уничтожь всех " + g.need + " светящихся роботов за 2:30.");
            }
            case RIDDLE -> {
                String[] r = RIDDLES[RND.nextInt(RIDDLES.length)];
                g.answers = Arrays.copyOfRange(r, 1, r.length);
                g.tries = 3;
                g.until = now + 20 * 60;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a7e[Мини-игра] ЗАГАДКА (ответ напиши в чат, 3 попытки, 60 секунд): \u00a7f" + r[0]);
            }
            case NO_LOOK -> {
                g.until = now + 20 * 50;
                g.nextVisit = now + 60;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a78[Мини-игра] НЕ СМОТРИ НА НЕГО 50 секунд. Если посмотришь прямо на Sonic.exe -- проиграл.");
            }
            case CLIMB -> {
                g.need = 28;
                if (g.startY + g.need > w.getTopY() - 4) return false;
                g.until = now + 20 * 150;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a7b[Мини-игра] БАШНЯ: поднимись на 28 блоков выше за 2:30. Sonic.exe будет ломать твою лестницу.");
            }
            case DIG -> {
                g.need = 24;
                if (g.startY - g.need < w.getBottomY() + 6) return false;
                g.until = now + 20 * 120;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a76[Мини-игра] ШАХТА: спустись на 24 блока вниз за 2:00. Sonic.exe идёт следом.");
            }
            case RUN -> {
                g.need = 380;
                g.until = now + 20 * 90;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a7a[Мини-игра] ЗАБЕГ: пробеги 380 блоков за 90 секунд. Sonic.exe гонится.");
            }
            case RING_RAIN -> {
                g.need = 12;
                g.until = now + 20 * 70;
                g.nextVisit = now;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a76[Мини-игра] ДОЖДЬ КОЛЕЦ: поймай 12 колец за 70 секунд. Каждое тает через 12 секунд.");
            }
            case BLIND -> {
                BlockPos sp = SonicExeEntity.findSpot(w, p.getBlockPos(), 45, 60, w.random);
                if (sp == null) return false;
                g.target = sp;
                g.until = now + 20 * 150;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a78[Мини-игра] СЛЕПОЙ ЗАБЕГ: вокруг тьма. Дойди до точки по стрелке за 2:30.");
            }
            case DUEL -> {
                g.need = 60;
                g.until = now + 20 * 90;
                Lines.speak(p, Lines.pick(Lines.MG_START));
                info(p, "\u00a7c[Мини-игра] ДУЭЛЬ: нанеси Sonic.exe 60 урона за 90 секунд.");
            }
        }
        GAMES.put(p.getUuid(), g);
        w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_ENDERMAN_STARE, SoundCategory.HOSTILE, 1f, 0.5f);
        return true;
    }

    // ---------- такт (раз в 10 тиков) ----------
    public static void tick(MinecraftServer server) {
        int now = server.getTicks();
        for (ServerPlayerEntity p : new ArrayList<>(server.getPlayerManager().getPlayerList())) {
            Game g = GAMES.get(p.getUuid());
            if (g == null) continue;
            try { step(p, g, now); } catch (Exception ignored) {}
        }
    }

    private static void hunt(ServerWorld w, ServerPlayerEntity p, boolean speedy) {
        SonicExeEntity e = SonicExeEntity.nearestTo(w, p.getPos());
        if (e == null) return;
        e.forceHunt(p);
        if (speedy) e.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 40, 0, false, false));
    }

    private static void marker(ServerWorld w, BlockPos t) {
        for (int i = 0; i < 14; i++) w.spawnParticles(ParticleTypes.HAPPY_VILLAGER, t.getX() + 0.5, t.getY() + i * 1.5, t.getZ() + 0.5, 1, 0.1, 0.1, 0.1, 0);
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4;
            w.spawnParticles(ParticleTypes.TOTEM_OF_UNDYING, t.getX() + 0.5 + Math.cos(a) * 1.6, t.getY() + 1, t.getZ() + 0.5 + Math.sin(a) * 1.6, 1, 0, 0, 0, 0);
        }
    }

    private static double hdist(ServerPlayerEntity p, BlockPos t) { return Math.hypot(p.getX() - (t.getX() + 0.5), p.getZ() - (t.getZ() + 0.5)); }

    private static void step(ServerPlayerEntity p, Game g, int now) {
        ServerWorld w = (ServerWorld) p.getWorld();
        int left = Math.max(0, (g.until - now + 19) / 20);
        boolean showBar = (now / 10) % 2 == 0;
        boolean sec = now % 20 < 10;     // раз в секунду

        switch (g.type) {
            case RING -> {
                for (UUID id : g.ents) {
                    Entity e = w.getEntity(id);
                    if (e != null) w.spawnParticles(ParticleTypes.END_ROD, e.getX(), e.getY() + 0.8, e.getZ(), 2, 0.1, 0.3, 0.1, 0.01);
                }
                int c = Loot.count(p, "ring_mg");
                if (c >= g.need) { Loot.take(p, "ring_mg", g.need); win(p, g, 2); return; }
                if (now >= g.until) { Loot.take(p, "ring_mg", 99); fail(p, g, "время вышло"); return; }
                if (showBar) bar(p, "\u00a76Кольца: " + c + "/" + g.need + "   \u00a77" + fmt(left));
            }
            case ESCAPE -> {
                BlockPos t = g.target;
                marker(w, t);
                double hd = hdist(p, t);
                if (hd < 2.5 && Math.abs(p.getY() - t.getY()) < 3) {
                    SonicExeEntity e = SonicExeEntity.nearestTo(w, p.getPos());
                    if (e != null) e.forceStagger(p, false, SonicExeEntity.STAGGER_TICKS * 2);
                    win(p, g, Math.min(3, PlayerProfile.get(p).defeats + 2));
                    return;
                }
                if (now >= g.until) { fail(p, g, "кольцо исчезло"); return; }
                if (showBar) bar(p, "\u00a7a" + arrow(p, t) + " Зелёное кольцо: " + Math.round(hd) + " м   \u00a77" + fmt(left));
            }
            case SILENCE -> {
                if (p.isSprinting()) { fail(p, g, "ты бежал"); return; }
                if (now >= g.until) { win(p, g, 2); return; }
                if (now % 40 == 0) w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_WARDEN_HEARTBEAT, SoundCategory.HOSTILE, 1f, 1f);
                if (now >= g.nextVisit) {
                    g.nextVisit = now + 200;
                    SonicExeEntity e = SonicExeEntity.nearestTo(w, p.getPos());
                    if (e != null) { e.visit(p); Lines.speak(p, "..."); }
                }
                if (showBar) bar(p, "\u00a77Тишина... " + fmt(left));
            }
            case EMERALD -> {
                int has = Loot.count(p, "emerald_mg");
                if (has > 0) {
                    g.aux++;
                    if (g.aux % 3 == 0) hunt(w, p, false);
                    if (g.aux >= 30) { Loot.take(p, "emerald_mg", 9); win(p, g, 2); return; }
                    if (showBar) bar(p, "\u00a7dДержи изумруд: " + (g.aux / 2) + "/15 с   \u00a77" + fmt(left));
                } else {
                    g.aux = 0;
                    Entity ie = g.ents.isEmpty() ? null : w.getEntity(g.ents.get(0));
                    if (ie != null) {
                        g.target = ie.getBlockPos();
                        w.spawnParticles(ParticleTypes.END_ROD, ie.getX(), ie.getY() + 0.8, ie.getZ(), 3, 0.1, 0.5, 0.1, 0.01);
                    }
                    if (showBar) bar(p, "\u00a7d" + arrow(p, g.target) + " Изумруд: " + Math.round(hdist(p, g.target)) + " м   \u00a77" + fmt(left));
                }
                if (now >= g.until) { Loot.take(p, "emerald_mg", 9); fail(p, g, "время вышло"); }
            }
            case SURVIVE -> {
                if (sec) hunt(w, p, true);
                if (now >= g.until) { win(p, g, p.getHealth() >= 14f ? 3 : 2); return; }
                if (showBar) bar(p, "\u00a7cВыживи! " + fmt(left) + "   \u00a77" + (int) Math.ceil(p.getHealth() / 2f) + " \u2665");
            }
            case CHECKPOINTS -> {
                BlockPos t = g.pts.get(g.count);
                marker(w, t);
                double hd = hdist(p, t);
                if (hd < 2.5 && Math.abs(p.getY() - t.getY()) < 4) {
                    g.count++;
                    w.playSound(null, p.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1f, 0.8f + g.count * 0.15f);
                    if (g.count >= g.pts.size()) { win(p, g, 2); return; }
                    info(p, "\u00a7b\u2714 Точка " + g.count + "/" + g.pts.size());
                    return;
                }
                if (now >= g.until) { fail(p, g, "время вышло"); return; }
                if (showBar) bar(p, "\u00a7b" + arrow(p, t) + " Точка " + (g.count + 1) + "/" + g.pts.size() + ": " + Math.round(hd) + " м   \u00a77" + fmt(left));
            }
            case BADNIKS -> {
                int alive = 0;
                for (UUID id : g.ents) { Entity e = w.getEntity(id); if (e != null && e.isAlive()) alive++; }
                if (alive == 0) { win(p, g, 2); return; }
                if (now >= g.until) { fail(p, g, "бадники остались"); return; }
                if (showBar) bar(p, "\u00a7cБадники: " + (g.need - alive) + "/" + g.need + "   \u00a77" + fmt(left));
            }
            case RIDDLE -> {
                if (now >= g.until) { fail(p, g, "время вышло"); return; }
                if (showBar) bar(p, "\u00a7eЗагадка: ответь в чат   \u00a77" + fmt(left) + "  попыток: " + g.tries);
            }
            case NO_LOOK -> {
                SonicExeEntity e = SonicExeEntity.nearestTo(w, p.getPos());
                if (e != null) {
                    if (now >= g.nextVisit) { g.nextVisit = now + 160; e.visit(p); }
                    if (e.distanceTo(p) < 45 && p.canSee(e)) {
                        Vec3d look = p.getRotationVec(1f);
                        Vec3d to = e.getEyePos().subtract(p.getEyePos()).normalize();
                        if (look.dotProduct(to) > 0.9) { fail(p, g, "ты посмотрел"); return; }
                    }
                }
                if (now >= g.until) { win(p, g, 2); return; }
                if (showBar) bar(p, "\u00a78Не смотри на него... " + fmt(left));
            }
            case CLIMB -> {
                int h = p.getBlockY() - g.startY;
                if (sec) hunt(w, p, false);
                if (h >= g.need) { win(p, g, 2); return; }
                if (now >= g.until) { fail(p, g, "время вышло"); return; }
                if (showBar) bar(p, "\u00a7bВысота: " + Math.max(0, h) + "/" + g.need + "   \u00a77" + fmt(left));
            }
            case DIG -> {
                int d = g.startY - p.getBlockY();
                if (sec) hunt(w, p, false);
                if (d >= g.need) { win(p, g, 2); return; }
                if (now >= g.until) { fail(p, g, "время вышло"); return; }
                if (showBar) bar(p, "\u00a76Глубина: " + Math.max(0, d) + "/" + g.need + "   \u00a77" + fmt(left));
            }
            case RUN -> {
                Vec3d cur = p.getPos();
                double hd = Math.hypot(cur.x - g.last.x, cur.z - g.last.z);
                if (hd < 8) g.dist += hd;
                g.last = cur;
                if (sec) hunt(w, p, false);
                if (g.dist >= g.need) { win(p, g, 2); return; }
                if (now >= g.until) { fail(p, g, "не добежал"); return; }
                if (showBar) bar(p, "\u00a7aЗабег: " + (int) g.dist + "/" + g.need + " м   \u00a77" + fmt(left));
            }
            case RING_RAIN -> {
                if (now >= g.nextVisit && g.count < 18) {
                    g.nextVisit = now + 30;
                    BlockPos base = p.getBlockPos().add(RND.nextInt(17) - 8, 0, RND.nextInt(17) - 8);
                    BlockPos sp = SonicExeEntity.findStandable(w, base);
                    if (sp != null) {
                        ItemEntity ie = new ItemEntity(w, sp.getX() + 0.5, sp.getY() + 0.3, sp.getZ() + 0.5, Loot.ringRain());
                        ie.setItemAge(5760);      // растает через ~12 секунд
                        ie.setGlowing(true);
                        w.spawnEntity(ie);
                        g.count++;
                    }
                }
                int c = Loot.count(p, "ring_rain");
                if (c >= g.need) { Loot.take(p, "ring_rain", 99); win(p, g, 1); return; }
                if (now >= g.until) { Loot.take(p, "ring_rain", 99); fail(p, g, "не успел"); return; }
                if (showBar) bar(p, "\u00a76Кольца: " + c + "/" + g.need + "   \u00a77" + fmt(left));
            }
            case BLIND -> {
                BlockPos t = g.target;
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 80, 0, false, false));
                if (sec) hunt(w, p, false);
                double hd = hdist(p, t);
                if (hd < 2.5 && Math.abs(p.getY() - t.getY()) < 3) { win(p, g, 3); return; }
                if (now >= g.until) { fail(p, g, "заблудился"); return; }
                if (showBar) bar(p, "\u00a78" + arrow(p, t) + " " + Math.round(hd) + " м   " + fmt(left));
            }
            case DUEL -> {
                if (sec) hunt(w, p, false);
                if (g.count >= g.need) { win(p, g, 2); return; }
                if (now >= g.until) { fail(p, g, "мало урона"); return; }
                if (showBar) bar(p, "\u00a7cДуэль: " + g.count + "/" + g.need + " урона   \u00a77" + fmt(left));
            }
        }
    }

    private static String arrow(ServerPlayerEntity p, BlockPos t) {
        if (t == null) return ARROWS[0];
        Vec3d v = p.getRotationVec(1f);
        double vl = Math.hypot(v.x, v.z);
        if (vl < 1e-4) return ARROWS[0];
        double vx = v.x / vl, vz = v.z / vl;
        double tx = t.getX() + 0.5 - p.getX(), tz = t.getZ() + 0.5 - p.getZ();
        double tl = Math.hypot(tx, tz);
        if (tl < 1e-4) return ARROWS[0];
        tx /= tl; tz /= tl;
        double ang = Math.toDegrees(Math.atan2(vx * tz - vz * tx, vx * tx + vz * tz));
        int idx = (int) ((Math.round(ang / 45.0) + 8) % 8);
        return ARROWS[idx];
    }

    // ---------- чат (загадки) ----------
    private static String norm(String s) { return s.toLowerCase(Locale.ROOT).replace('ё', 'е').replaceAll("[^\\p{L}\\p{Nd} ]", " ").trim(); }

    private static void onChat(ServerPlayerEntity p, String msg) {
        Game g = GAMES.get(p.getUuid());
        if (g == null || g.type != Type.RIDDLE || msg == null) return;
        String n = norm(msg);
        List<String> words = Arrays.asList(n.split("\\s+"));
        boolean ok = false;
        for (String a0 : g.answers) {
            String a = norm(a0);
            boolean numeric = a.chars().allMatch(Character::isDigit);
            if (numeric ? words.contains(a) : n.contains(a)) { ok = true; break; }
        }
        if (ok) { win(p, g, g.tries == 3 ? 2 : 1); return; }
        g.tries--;
        if (g.tries <= 0) fail(p, g, "ответ неверный");
        else Lines.speak(p, "Нет. Осталось попыток: " + g.tries);
    }

    // ---------- шум (копаешь/строишь) ----------
    public static void noise(ServerPlayerEntity p, Vec3d loc) {
        Game g = GAMES.get(p.getUuid());
        if (g != null && g.type == Type.SILENCE) { fail(p, g, "шум"); return; }
        if (!(p.getWorld() instanceof ServerWorld w)) return;
        for (SonicExeEntity e : w.getEntitiesByType(dev.sonicexe.ModEntities.SONIC_EXE, new Box(loc, loc).expand(90), x -> true)) {
            e.hearNoise(loc, p);
        }
    }

    /** Игрок ударил Sonic.exe (для мини-игры "Дуэль"). */
    public static void sonicHurt(PlayerEntity attacker, float amount) {
        Game g = GAMES.get(attacker.getUuid());
        if (g != null && g.type == Type.DUEL) g.count += Math.round(amount);
    }

    // ---------- итоги ----------
    private static void cleanup(ServerWorld w, Game g) {
        for (UUID id : g.ents) { Entity e = w.getEntity(id); if (e != null) e.discard(); }
    }

    private static void fail(ServerPlayerEntity p, Game g, String why) {
        ServerWorld w = (ServerWorld) p.getWorld();
        cleanup(w, g);
        GAMES.remove(p.getUuid());
        Lines.speak(p, Lines.pick(Lines.MG_FAIL) + " \u00a77(" + why + ")");
        p.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 200, 0));
        SonicExeEntity e = SonicExeEntity.nearestTo(w, p.getPos());
        if (e != null) e.startRage(p, 200);
        schedule(p.getUuid(), w.getServer().getTicks());
    }

    private static void win(ServerPlayerEntity p, Game g, int tier) {
        ServerWorld w = (ServerWorld) p.getWorld();
        cleanup(w, g);
        GAMES.remove(p.getUuid());
        Lines.speak(p, Lines.pick(Lines.MG_WIN));
        Loot.give(p, tier, p.getPos());
        p.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("\u00a7a\u00a7lПОБЕДА")));
        p.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("\u00a77Мини-игра пройдена")));
        schedule(p.getUuid(), w.getServer().getTicks());
    }

    public static void cancel(ServerPlayerEntity p) {
        Game g = GAMES.remove(p.getUuid());
        if (g != null && p.getWorld() instanceof ServerWorld w) cleanup(w, g);
    }

    public static void clearAll(MinecraftServer server) {
        for (ServerPlayerEntity p : server.getPlayerManager().getPlayerList()) cancel(p);
        GAMES.clear();
    }
}
