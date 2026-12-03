package ru.jjkdop.seal;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.PortalInfo;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.ITeleporter;
import ru.jjkdop.JjkDop;
import ru.jjkdop.content.CubeItem;
import ru.jjkdop.content.CubeKeeper;
import ru.jjkdop.content.ModContent;
import ru.jjkdop.mana.Mana;

import javax.annotation.Nullable;
import java.util.UUID;
import java.util.function.Function;

public final class SealService {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION, JjkDop.id("seal"));
    private static final int CENTER_Y = 100;
    private static final int HALF = 8;
    public static final Vec3 INSIDE = new Vec3(0.5, CENTER_Y - HALF + 1, 0.5);

    private SealService() {}

    // ---------- куб ----------

    public static ItemStack issueCube(MinecraftServer server) {
        SealData data = SealData.get(server);
        data.cubeId = UUID.randomUUID();
        data.setDirty();
        ItemStack stack = new ItemStack(ModContent.PRISON_CUBE.get());
        sync(stack, data);
        return stack;
    }

    public static void sync(ItemStack stack, SealData data) {
        CompoundTag tag = stack.getOrCreateTag();
        if (data.cubeId != null) tag.putUUID(CubeItem.ID_TAG, data.cubeId);
        if (data.occupant != null) tag.putString(CubeItem.NAME_TAG, data.occupantName);
        else tag.remove(CubeItem.NAME_TAG);
    }

    public static void give(ServerPlayer player, ItemStack stack) {
        if (!player.getInventory().add(stack)) player.drop(stack, false);
    }

    public static void rescue(ItemEntity entity, BlockPos spawn) {
        entity.setDeltaMovement(Vec3.ZERO);
        entity.teleportTo(spawn.getX() + 0.5, spawn.getY() + 1, spawn.getZ() + 0.5);
    }

    /** Куб выпадает из рук и некоторое время его никто не может поднять. */
    private static void dropCube(ServerPlayer holder, ItemStack stack, int lockTicks) {
        ItemStack copy = stack.copy();
        stack.setCount(0);
        ItemEntity item = new ItemEntity(holder.level(), holder.getX(), holder.getY() + 0.5, holder.getZ(), copy);
        item.setDeltaMovement(Vec3.ZERO);
        item.setPickUpDelay(lockTicks);
        item.setUnlimitedLifetime();
        item.setInvulnerable(true);
        holder.level().addFreshEntity(item);
    }

    // ---------- запечатывание ----------

    public static boolean canSeal(LivingEntity target) {
        return target.isAlive() && !(target instanceof CubeKeeper) && !(target instanceof EnderDragon)
                && (target instanceof Mob || target instanceof ServerPlayer)
                && target.level().dimension() != DIMENSION;
    }

    public static boolean seal(ServerPlayer caster, LivingEntity target, ItemStack cube) {
        MinecraftServer server = caster.server;
        SealData data = SealData.get(server);
        ServerLevel box = server.getLevel(DIMENSION);
        if (box == null || data.occupant != null || !data.isCurrent(cube) || !canSeal(target)) return false;

        boolean self = target == caster;
        int targetMana = target instanceof ServerPlayer p ? Mana.get(p) : 0;
        String name = target.getName().getString();
        CompoundTag origin = SealData.place(target.level().dimension().location().toString(), target.blockPosition());
        ServerLevel from = (ServerLevel) target.level();
        burst(from, target.position());
        buildBox(box);
        target.stopRiding();
        target.ejectPassengers();

        if (target instanceof ServerPlayer player) {
            origin.putInt("Mode", player.gameMode.getGameModeForPlayer().getId());
            data.pending.remove(player.getUUID());
            data.occupant = player.getUUID();
            data.occupantIsPlayer = true;
            player.stopUsingItem();
            if (player.isSleeping()) player.stopSleeping();
            player.closeContainer();
            // Куб при самозапечатывании остаётся в мире.
            if (self) dropCube(caster, cube, Math.max(40, Mana.cubeLockTicks(targetMana)));
            player.teleportTo(box, INSIDE.x, INSIDE.y, INSIDE.z, player.getYRot(), player.getXRot());
            if (player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL) player.setGameMode(GameType.ADVENTURE);
            player.sendSystemMessage(Component.translatable(self ? "msg.jjkdop.self_sealed" : "msg.jjkdop.sealed"));
            data.snapshot = new CompoundTag();
        } else {
            Mob mob = (Mob) target;
            CompoundTag snapshot = new CompoundTag();
            if (!mob.saveAsPassenger(snapshot)) return false;
            forceChunks(box, true);
            Entity moved = move(mob, box, INSIDE);
            if (!(moved instanceof Mob inside)) return false;
            inside.setNoAi(true);
            inside.setInvulnerable(true);
            inside.setPersistenceRequired();
            data.occupant = inside.getUUID();
            data.occupantIsPlayer = false;
            data.snapshot = snapshot;
        }
        data.selfSealed = self;
        data.occupantName = name;
        data.origin = origin;
        data.sealedTicks = 0;
        data.setDirty();
        forceChunks(box, true);

        if (!self) {
            sync(cube, data);
            int lock = Mana.cubeLockTicks(targetMana);
            if (lock > 0) {
                dropCube(caster, cube, lock);
                caster.sendSystemMessage(Component.translatable("msg.jjkdop.cube_heavy", lock / 20));
            }
        }
        // Выпавший куб (самозапечатывание или тяжёлый пленник) должен сразу показать пленника.
        refreshGroundCube(server);
        server.getPlayerList().broadcastSystemMessage(Component.translatable("msg.jjkdop.broadcast_sealed", name), false);
        return true;
    }

    private static void refreshGroundCube(MinecraftServer server) {
        SealData data = SealData.get(server);
        for (ServerLevel level : server.getAllLevels()) {
            for (ItemEntity item : level.getEntities(EntityType.ITEM, e -> data.isCurrent(e.getItem()))) {
                ItemStack updated = item.getItem().copy();
                sync(updated, data);
                item.setItem(updated);
            }
        }
    }

    // ---------- освобождение ----------

    public static void releaseAt(ServerPlayer user, ServerLevel level, BlockPos pos) {
        SealData data = SealData.get(user.server);
        if (level.dimension() == DIMENSION || data.occupant == null) return;
        if (!level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
            user.displayClientMessage(Component.translatable("msg.jjkdop.no_space"), true);
            return;
        }
        if (!release(user.server, level, Vec3.atBottomCenterOf(pos))) {
            user.displayClientMessage(Component.translatable("msg.jjkdop.try_again"), true);
        }
    }

    /** Освобождает пленника туда, откуда его запечатали. */
    public static boolean releaseToOrigin(MinecraftServer server) {
        SealData data = SealData.get(server);
        ServerLevel level = originLevel(server, data.origin);
        BlockPos pos = data.origin.contains("Pos") ? BlockPos.of(data.origin.getLong("Pos")) : level.getSharedSpawnPos();
        return release(server, level, Vec3.atBottomCenterOf(pos));
    }

    public static ServerLevel originLevel(MinecraftServer server, CompoundTag place) {
        ResourceLocation id = ResourceLocation.tryParse(place.getString("Dim"));
        ServerLevel level = id == null ? null : server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        return level == null || level.dimension() == DIMENSION ? server.overworld() : level;
    }

    public static boolean release(MinecraftServer server, ServerLevel level, Vec3 pos) {
        SealData data = SealData.get(server);
        ServerLevel box = server.getLevel(DIMENSION);
        if (data.occupant == null || box == null) return false;

        if (data.occupantIsPlayer) {
            CompoundTag target = SealData.place(level.dimension().location().toString(), BlockPos.containing(pos));
            target.putInt("Mode", data.origin.getInt("Mode"));
            UUID id = data.occupant;
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            data.clearOccupant();
            if (player != null) arrive(player, target);
            else data.pending.put(id, target);
            data.setDirty();
        } else {
            forceChunks(box, true);
            Entity inside = box.getEntity(data.occupant);
            if (inside == null) {
                if (!box.areEntitiesLoaded(ChunkPos.asLong(0, 0))) return false;
                Entity restored = EntityType.loadEntityRecursive(data.snapshot.copy(), level, e -> {
                    e.moveTo(pos.x, pos.y, pos.z, e.getYRot(), e.getXRot());
                    return e;
                });
                if (restored == null || !level.addFreshEntity(restored)) return false;
            } else {
                Entity out = move(inside, level, pos);
                if (out == null) return false;
                if (out instanceof Mob mob) {
                    mob.setNoAi(data.snapshot.getBoolean("NoAI"));
                    mob.setInvulnerable(data.snapshot.getBoolean("Invulnerable"));
                }
            }
            data.clearOccupant();
        }
        forceChunks(box, false);
        refreshGroundCube(server);
        burst(level, pos);
        return true;
    }

    /** Телепортирует освобождённого игрока и возвращает режим игры. */
    public static void arrive(ServerPlayer player, CompoundTag place) {
        ServerLevel level = originLevel(player.server, place);
        BlockPos pos = BlockPos.of(place.getLong("Pos"));
        player.teleportTo(level, pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, player.getYRot(), player.getXRot());
        player.setGameMode(GameType.byId(place.getInt("Mode")));
        player.fallDistance = 0;
        player.sendSystemMessage(Component.translatable("msg.jjkdop.released"));
    }

    // ---------- измерение ----------

    public static void buildBox(ServerLevel box) {
        BlockState wall = ModContent.VOID_WALL.get().defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -HALF; x <= HALF; x++) {
            for (int y = -HALF; y <= HALF; y++) {
                for (int z = -HALF; z <= HALF; z++) {
                    boolean shell = Math.abs(x) == HALF || Math.abs(y) == HALF || Math.abs(z) == HALF;
                    pos.set(x, CENTER_Y + y, z);
                    BlockState want = shell ? wall : Blocks.AIR.defaultBlockState();
                    if (box.getBlockState(pos) != want) box.setBlock(pos, want, 2);
                }
            }
        }
    }

    public static boolean isInside(Entity e) {
        return e.level().dimension() == DIMENSION && Math.abs(e.getX()) < HALF && Math.abs(e.getZ()) < HALF
                && e.getY() > CENTER_Y - HALF && e.getY() < CENTER_Y + HALF;
    }

    public static boolean isSealed(Entity e) {
        if (e.getServer() == null) return false;
        return e.getUUID().equals(SealData.get(e.getServer()).occupant);
    }

    private static void forceChunks(ServerLevel box, boolean force) {
        for (int x = -1; x <= 0; x++) {
            for (int z = -1; z <= 0; z++) box.setChunkForced(x, z, force);
        }
    }

    @Nullable
    private static Entity move(Entity entity, ServerLevel to, Vec3 pos) {
        if (entity.level() == to) {
            entity.teleportTo(pos.x, pos.y, pos.z);
            return entity;
        }
        return entity.changeDimension(to, new ITeleporter() {
            @Override
            public PortalInfo getPortalInfo(Entity e, ServerLevel dest, Function<ServerLevel, PortalInfo> def) {
                return new PortalInfo(pos, Vec3.ZERO, e.getYRot(), e.getXRot());
            }

            @Override
            public Entity placeEntity(Entity e, ServerLevel current, ServerLevel dest, float yaw,
                                      Function<Boolean, Entity> reposition) {
                return reposition.apply(false);
            }
        });
    }

    public static void burst(ServerLevel level, Vec3 pos) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y + 1, pos.z, 120, 0.4, 0.8, 0.4, 0.15);
        level.sendParticles(ParticleTypes.FLASH, pos.x, pos.y + 1, pos.z, 1, 0, 0, 0, 0);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.END_PORTAL_SPAWN, SoundSource.PLAYERS, 0.5F, 1.4F);
    }
}
