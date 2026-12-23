package dev.sonicexe.entity;

/** Идентификаторы анимаций (синхронизируются на клиент через DataTracker). */
public final class Anim {
    private Anim() {}
    public static final int NORMAL = 0, CHARGE = 1, DASH = 2, RAGE = 3, LAUGH = 4, GLITCH = 5,
            SCAN = 6, LISTEN = 7, SNIFF = 8, MINE = 9, BUILD = 10, PILLAR = 11, STALK = 12, AMBUSH = 13,
            POINT = 14, DANCE = 15, WAVE = 16, CLAP = 17, EMERGE = 18, CONFUSED = 19, SIT = 20,
            SWIM = 21, ROLL = 22, ROAR = 23, TRACK = 24, LEAP = 25,
            // v5: спецспособности
            SLAM = 26, ERUPT = 27, CHAOS = 28, GRAB = 29, SCREAM = 30, HOMING = 31, METEOR = 32, POWERUP = 33;

    /** Виды атак: 1 удар правой, 2 левой, 3 крест, 4 удар сверху, 5 пинок, 6 укус-выпад. */
    public static final int ATK_SLASH_R = 1, ATK_SLASH_L = 2, ATK_CROSS = 3, ATK_SMASH = 4, ATK_KICK = 5, ATK_BITE = 6;
}
