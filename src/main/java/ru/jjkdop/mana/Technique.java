package ru.jjkdop.mana;

public enum Technique {
    INFINITY("infinity", 30),
    SHRINE("shrine", 8),
    TEN_SHADOWS("shadows", 45),
    BLOOD("blood", 6),
    BOOGIE("boogie", 5),
    CURSED_SPEECH("speech", 20);

    public final String key;
    public final int cooldownSeconds;

    Technique(String key, int cooldownSeconds) {
        this.key = key;
        this.cooldownSeconds = cooldownSeconds;
    }
}
