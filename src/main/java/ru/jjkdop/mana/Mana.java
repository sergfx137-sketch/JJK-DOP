package ru.jjkdop.mana;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

/** Уровень маны игрока. Сохраняется после смерти. */
public final class Mana {
    public static final int MAX = 10000;
    private static final String KEY = "JjkDopMana";

    private Mana() {}

    public static CompoundTag persisted(Player player) {
        CompoundTag root = player.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static int get(Player player) {
        return persisted(player).getInt(KEY);
    }

    public static void set(Player player, int value) {
        persisted(player).putInt(KEY, Math.max(0, Math.min(MAX, value)));
    }

    /** 50+ → 10 с; 100+ → 30 с; каждые следующие 100 уровней +5 с. */
    public static int cubeLockTicks(int level) {
        if (level < 50) return 0;
        if (level < 100) return 10 * 20;
        return Math.min(32000, (30 + (level / 100 - 1) * 5) * 20);
    }

    /** Выше 100 уровня: 1%, и +1% за каждые следующие 100 уровней. */
    public static int breakoutPercent(int level) {
        return level <= 100 ? 0 : Math.min(100, level / 100);
    }
}
