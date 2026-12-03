package ru.jjkdop.seal;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import ru.jjkdop.content.CubeItem;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Состояние единственного куба. Хранится в мире, поэтому пленник не теряется вместе с предметом. */
public class SealData extends SavedData {
    private static final String NAME = "jjkdop_seal";

    @Nullable public UUID cubeId;
    @Nullable public UUID occupant;
    public boolean occupantIsPlayer;
    public boolean selfSealed;
    public String occupantName = "";
    /** Снимок моба на случай, если сущность в измерении пропала. */
    public CompoundTag snapshot = new CompoundTag();
    /** Откуда запечатали и каким был режим игры. */
    public CompoundTag origin = new CompoundTag();
    public int sealedTicks;
    /** Игроки, освобождённые пока были не в сети. */
    public final Map<UUID, CompoundTag> pending = new HashMap<>();

    public static SealData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(SealData::load, SealData::new, NAME);
    }

    private static SealData load(CompoundTag tag) {
        SealData d = new SealData();
        if (tag.hasUUID("Cube")) d.cubeId = tag.getUUID("Cube");
        if (tag.hasUUID("Occupant")) d.occupant = tag.getUUID("Occupant");
        d.occupantIsPlayer = tag.getBoolean("IsPlayer");
        d.selfSealed = tag.getBoolean("Self");
        d.occupantName = tag.getString("Name");
        d.snapshot = tag.getCompound("Snapshot");
        d.origin = tag.getCompound("Origin");
        d.sealedTicks = tag.getInt("Ticks");
        CompoundTag p = tag.getCompound("Pending");
        for (String key : p.getAllKeys()) d.pending.put(UUID.fromString(key), p.getCompound(key));
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        if (cubeId != null) tag.putUUID("Cube", cubeId);
        if (occupant != null) tag.putUUID("Occupant", occupant);
        tag.putBoolean("IsPlayer", occupantIsPlayer);
        tag.putBoolean("Self", selfSealed);
        tag.putString("Name", occupantName);
        tag.put("Snapshot", snapshot);
        tag.put("Origin", origin);
        tag.putInt("Ticks", sealedTicks);
        CompoundTag p = new CompoundTag();
        pending.forEach((id, t) -> p.put(id.toString(), t));
        tag.put("Pending", p);
        return tag;
    }

    public void clearOccupant() {
        occupant = null;
        occupantIsPlayer = false;
        selfSealed = false;
        occupantName = "";
        snapshot = new CompoundTag();
        origin = new CompoundTag();
        sealedTicks = 0;
        setDirty();
    }

    public boolean isCurrent(ItemStack stack) {
        return cubeId != null && stack.hasTag() && stack.getTag().hasUUID(CubeItem.ID_TAG)
                && stack.getTag().getUUID(CubeItem.ID_TAG).equals(cubeId);
    }

    public static CompoundTag place(String dimension, BlockPos pos) {
        CompoundTag t = new CompoundTag();
        t.putString("Dim", dimension);
        t.putLong("Pos", pos.asLong());
        return t;
    }
}
