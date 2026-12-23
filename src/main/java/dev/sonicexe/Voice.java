package dev.sonicexe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Озвучка Xenophanes. Когда он произносит реплику, играет случайный клип из группы (spot, taunt, laugh, search, rage, hurt, lowhp, kill, spawn, glitch).
 * Клипы не входят в мод: их кладут в voice_clips/<группа>/ и запускают tools/add_voice.py -- он конвертирует аудио в OGG (моно),
 * прописывает sounds.json и assets/sonicexe/voice_manifest.json. Группы без клипов молчат (ошибок нет).
 */
public final class Voice {
    private Voice() {}

    public static final String[] GROUPS = {"spot", "taunt", "laugh", "search", "rage", "hurt", "lowhp", "kill", "spawn", "glitch", "rage_intro"};
    private static final Map<String, SoundEvent> EVENTS = new HashMap<>();
    private static final Set<String> AVAILABLE = new HashSet<>();
    private static final java.util.Random R = new java.util.Random();

    public static void register() {
        for (String g : GROUPS) {
            Identifier id = new Identifier(SonicExeMod.MOD_ID, "voice_" + g);
            EVENTS.put(g, Registry.register(Registries.SOUND_EVENT, id, SoundEvent.of(id)));
        }
        try (InputStream in = Voice.class.getResourceAsStream("/assets/sonicexe/voice_manifest.json")) {
            if (in != null) {
                JsonObject o = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                JsonArray arr = o.getAsJsonArray("groups");
                if (arr != null) for (JsonElement e : arr) AVAILABLE.add(e.getAsString());
            }
        } catch (Exception ignored) {
            // нет манифеста -- озвучка просто выключена
        }
    }

    public static boolean has(String group) { return AVAILABLE.contains(group); }

    /** Проигрывает клип из группы от лица сущности (слышно в радиусе ~32 блоков). */
    public static void play(ServerWorld w, Entity src, String group) {
        SoundEvent ev = EVENTS.get(group);
        if (ev == null || !AVAILABLE.contains(group)) return;
        w.playSound(null, src.getX(), src.getY() + 1.5, src.getZ(), ev, SoundCategory.HOSTILE, 2.0f, 0.96f + R.nextFloat() * 0.08f);
    }

    /** Проигрывает клип в точке (громко, без затухания на расстоянии ~48 блоков) -- для реплики перед яростью. */
    public static void playAt(ServerWorld w, double x, double y, double z, String group, float volume) {
        SoundEvent ev = EVENTS.get(group);
        if (ev == null || !AVAILABLE.contains(group)) return;
        w.playSound(null, x, y, z, ev, SoundCategory.HOSTILE, volume, 1.0f);
    }
}
