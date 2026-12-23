package dev.sonicexe;

import dev.sonicexe.entity.SonicExeEntity;
import net.minecraft.entity.boss.BossBar;
import net.minecraft.entity.boss.ServerBossBar;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.s2c.play.PlaySoundFromEntityS2CPacket;
import net.minecraft.network.packet.s2c.play.StopSoundS2CPacket;
import net.minecraft.network.packet.s2c.play.SubtitleS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleFadeS2CPacket;
import net.minecraft.network.packet.s2c.play.TitleS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Режим ярости Xenophanes на экране игрока: полоса-таймер (1:30), музыка и QTE (быстрые реакции).
 * QTE: появляется подсказка по центру экрана и у тебя ~1.7-2 секунды. Успех -- ярость короче на 3 с и он оглушён на миг;
 * провал -- удар (3 сердца), замедление, он оказывается за спиной, ярость длиннее на 3 с (но не дольше 2:00).
 */
public final class RageEvent {
    public static final int MAX_TICKS = 2400;

    private enum Q {
        JUMP("ПРЫГАЙ!", "оторвись от земли"), SNEAK("ПРИСЯДЬ!", "удерживай Shift"), SPRINT("БЕГИ!", "беги, не останавливаясь"),
        STILL("ЗАМРИ!", "не двигайся"), HIT("УДАРЬ МЕНЯ!", "попади по Xenophanes"), LOOK_AWAY("ОТВЕРНИСЬ!", "не смотри на него"),
        LOOK_AT("СМОТРИ НА МЕНЯ!", "держи его в центре экрана"), BLOCK("ЩИТ!", "подними щит");
        final String title, hint;
        Q(String title, String hint) { this.title = title; this.hint = hint; }
    }

    private final SonicExeEntity sonic;
    private final ServerPlayerEntity target;
    private final ServerBossBar bar = new ServerBossBar(Text.literal("ЯРОСТЬ"), BossBar.Color.RED, BossBar.Style.NOTCHED_10);
    private final Random rnd = new Random();
    private final int total;
    private int elapsed, nextQte, window, windowLeft, progress;
    private final int musicDelay = Voice.has("rage_intro") ? 110 : 0;   // сначала он говорит, потом начинается музыка
    private int streak, fails;
    private Q current, last;
    private boolean wasOnGround, hitDone, finished;
    private final List<ServerPlayerEntity> viewers = new ArrayList<>();

    public RageEvent(SonicExeEntity sonic, ServerPlayerEntity target, int total) {
        this.sonic = sonic;
        this.target = target;
        this.total = total;
        this.nextQte = 30 + 150;       // после вступления: первая проверка через ~6 секунд
        bar.setDarkenSky(true);
        bar.setThickenFog(true);
        bar.addPlayer(target);
        viewers.add(target);
        // убираем ванильную музыку и запускаем нашу
        target.networkHandler.sendPacket(new StopSoundS2CPacket(null, SoundCategory.MUSIC));
        if (musicDelay == 0) playMusic(target);
    }

    private static void playMusic(ServerPlayerEntity p) {
        p.networkHandler.sendPacket(new PlaySoundFromEntityS2CPacket(Registries.SOUND_EVENT.getEntry(ModSounds.RAGE_MUSIC), SoundCategory.MASTER, p, 1.0f, 1.0f, p.getWorld().getRandom().nextLong()));
    }

    /** Вызывается каждый тик ярости. Возвращает поправку к оставшемуся времени ярости (в тиках). */
    public int tick(ServerWorld sw, int remaining, boolean introDone) {
        if (finished) return 0;
        elapsed++;
        if (target == null || !target.isAlive() || target.isRemoved() || target.getWorld() != sw) { finish(); return -remaining; }

        // таймер на экране (и у других игроков рядом)
        int sec = Math.max(0, (remaining + 19) / 20);
        bar.setName(Text.literal("\u00a7c\u00a7lЯРОСТЬ XENOPHANES \u00a7f" + (sec / 60) + ":" + String.format("%02d", sec % 60) + (streak > 1 ? "  \u00a7a\u00d7" + streak : "")));
        bar.setPercent(Math.max(0f, Math.min(1f, remaining / (float) total)));
        if (elapsed % 20 == 0) {
            for (ServerPlayerEntity p : sw.getPlayers()) {
                boolean near = p == target || p.squaredDistanceTo(sonic) < 48 * 48;
                if (near && !viewers.contains(p)) { bar.addPlayer(p); viewers.add(p); if (elapsed >= musicDelay) playMusic(p); }
                else if (!near && viewers.contains(p)) { bar.removePlayer(p); viewers.remove(p); p.networkHandler.sendPacket(new StopSoundS2CPacket(ModSounds.RAGE_MUSIC_ID, SoundCategory.MASTER)); }
            }
        }
        // зацикливание трека, если ярость длиннее 105 секунд
        if (musicDelay > 0 && elapsed == musicDelay) for (ServerPlayerEntity p : viewers) playMusic(p);
        if (elapsed > musicDelay && (elapsed - musicDelay) % ModSounds.RAGE_MUSIC_TICKS == 0) for (ServerPlayerEntity p : viewers) playMusic(p);

        if (!introDone) return 0;
        int delta = 0;
        if (current != null) delta = runQte(sw);
        else if (--nextQte <= 0) startQte(sw, remaining);
        return delta;
    }

    // ------------------------------------------------------------------ QTE

    private void startQte(ServerWorld sw, int remaining) {
        List<Q> pool = new ArrayList<>(List.of(Q.JUMP, Q.SNEAK, Q.SPRINT, Q.STILL, Q.HIT, Q.LOOK_AWAY, Q.LOOK_AT));
        if (target.getMainHandStack().isOf(Items.SHIELD) || target.getOffHandStack().isOf(Items.SHIELD)) pool.add(Q.BLOCK);
        if (last != null) pool.remove(last);
        current = pool.get(rnd.nextInt(pool.size()));
        last = current;
        double late = 1.0 - Math.min(1.0, elapsed / (double) total);          // чем дольше ярость, тем меньше времени
        window = windowLeft = (int) (34 + 14 * late) + (current == Q.STILL ? 10 : 0);
        progress = 0;
        wasOnGround = target.isOnGround();
        hitDone = false;
        target.networkHandler.sendPacket(new TitleFadeS2CPacket(0, window, 4));
        target.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("\u00a77" + current.hint)));
        target.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("\u00a7c\u00a7l\u26A0 " + current.title)));
        sw.playSound(null, target.getBlockPos(), SoundEvents.BLOCK_NOTE_BLOCK_BIT.value(), SoundCategory.HOSTILE, 1.6f, 1.9f);
    }

    private int runQte(ServerWorld sw) {
        windowLeft--;
        boolean ok = false;
        Vec3d look = target.getRotationVec(1f);
        Vec3d toSonic = sonic.getEyePos().subtract(target.getEyePos()).normalize();
        double dot = look.dotProduct(toSonic);
        switch (current) {
            case JUMP -> {
                if (target.isOnGround()) wasOnGround = true;
                ok = wasOnGround && !target.isOnGround() && target.getVelocity().y > 0.2;
            }
            case SNEAK -> { progress = target.isSneaking() ? progress + 1 : 0; ok = progress >= 12; }
            case SPRINT -> { progress = target.isSprinting() ? progress + 1 : 0; ok = progress >= 18; }
            case STILL -> { progress = PlayerProfile.get(target).horizontalSpeed() < 0.02 && target.isOnGround() ? progress + 1 : 0; ok = progress >= 28; }
            case HIT -> ok = hitDone;
            case LOOK_AWAY -> { progress = dot < -0.35 ? progress + 1 : 0; ok = progress >= 12; }
            case LOOK_AT -> { progress = (dot > 0.95 && target.canSee(sonic)) ? progress + 1 : 0; ok = progress >= 16; }
            case BLOCK -> { progress = target.isBlocking() ? progress + 1 : 0; ok = progress >= 10; }
        }
        // обратный отсчёт в подзаголовке
        if (windowLeft % 6 == 0 && !ok) {
            int bars = Math.max(0, windowLeft * 10 / Math.max(1, window));
            target.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("\u00a7e" + "\u25AE".repeat(bars) + "\u00a78" + "\u25AE".repeat(10 - bars) + "  \u00a77" + current.hint)));
        }
        if (ok) return success(sw);
        if (windowLeft <= 0) return fail(sw);
        return 0;
    }

    private int success(ServerWorld sw) {
        streak++;
        current = null;
        nextQte = nextDelay();
        target.networkHandler.sendPacket(new TitleFadeS2CPacket(0, 8, 6));
        target.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("")));
        target.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("\u00a7a\u00a7l\u2714 ВЕРНО")));
        sw.playSound(null, target.getBlockPos(), SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, SoundCategory.PLAYERS, 1.2f, 1.4f);
        sonic.qteSuccess(target);
        return -60;      // ярость короче на 3 секунды
    }

    private int fail(ServerWorld sw) {
        streak = 0;
        fails++;
        current = null;
        nextQte = nextDelay();
        target.networkHandler.sendPacket(new TitleFadeS2CPacket(0, 10, 6));
        target.networkHandler.sendPacket(new SubtitleS2CPacket(Text.literal("")));
        target.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("\u00a74\u00a7l\u2716 СЛИШКОМ МЕДЛЕННО")));
        sw.playSound(null, target.getBlockPos(), SoundEvents.ENTITY_WARDEN_SONIC_BOOM, SoundCategory.HOSTILE, 0.8f, 1.6f);
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS, 50, 1));
        target.addStatusEffect(new StatusEffectInstance(StatusEffects.DARKNESS, 40, 0));
        sonic.qtePunish(target);
        return 60;       // ярость длиннее на 3 секунды (общий предел -- 2:00)
    }

    private int nextDelay() {
        double late = elapsed / (double) total;          // к концу ярости проверки чаще
        return (int) (150 - 50 * Math.min(1.0, late)) + rnd.nextInt(60);
    }

    /** Игрок ударил Xenophanes (вызывается из сущности). */
    public void onHit(PlayerEntity p) { if (p == target) hitDone = true; }

    public int fails() { return fails; }

    public ServerPlayerEntity target() { return target; }

    /** Закрывает полосу и останавливает музыку. */
    public void finish() {
        if (finished) return;
        finished = true;
        bar.clearPlayers();
        for (ServerPlayerEntity p : viewers) p.networkHandler.sendPacket(new StopSoundS2CPacket(ModSounds.RAGE_MUSIC_ID, SoundCategory.MASTER));
        viewers.clear();
        if (target != null) {
            target.networkHandler.sendPacket(new TitleFadeS2CPacket(0, 0, 0));
            target.networkHandler.sendPacket(new TitleS2CPacket(Text.literal("")));
        }
    }
}
