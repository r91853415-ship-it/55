package dev.sonicexe;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;

/** Звуки мода. Музыка ярости: assets/sonicexe/sounds/rage_music.ogg (105.5 с). */
public final class ModSounds {
    private ModSounds() {}

    public static final Identifier RAGE_MUSIC_ID = new Identifier(SonicExeMod.MOD_ID, "rage_music");
    public static final SoundEvent RAGE_MUSIC = Registry.register(Registries.SOUND_EVENT, RAGE_MUSIC_ID, SoundEvent.of(RAGE_MUSIC_ID));
    /** Длина трека в тиках: после неё музыка запускается заново, если ярость затянулась. */
    public static final int RAGE_MUSIC_TICKS = 2110;

    public static void register() { /* загрузка класса регистрирует звуки */ }
}
