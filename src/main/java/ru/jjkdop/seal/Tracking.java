package ru.jjkdop.seal;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Слежение за целью, пока игрок удерживает ПКМ с пустым кубом. */
public final class Tracking {
    private static final int PLAYER_TICKS = 100; // 5 секунд
    private static final int SELF_TICKS = 60;
    private static final int GRACE = 5;
    private static final double RANGE = 16;
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private static final class Session {
        UUID target;
        int progress;
        int lost;
    }

    private Tracking() {}

    /** @return true, если нужно начать удерживать куб. Мобы запечатываются сразу. */
    public static boolean start(ServerPlayer player) {
        SealData data = SealData.get(player.server);
        ItemStack cube = player.getUseItem().isEmpty() ? heldCube(player, data) : player.getUseItem();
        if (cube == null) return false;
        if (data.occupant != null) {
            player.displayClientMessage(Component.translatable("msg.jjkdop.occupied"), true);
            return false;
        }
        LivingEntity target = lookTarget(player);
        if (target == null) {
            if (!player.isShiftKeyDown() || !SealService.canSeal(player)) {
                player.displayClientMessage(Component.translatable("msg.jjkdop.no_target"), true);
                return false;
            }
            target = player;
        } else if (!(target instanceof ServerPlayer)) {
            SealService.seal(player, target, cube);
            return false;
        }
        Session s = new Session();
        s.target = target.getUUID();
        SESSIONS.put(player.getUUID(), s);
        return true;
    }

    public static void tick(ServerPlayer player) {
        Session s = SESSIONS.get(player.getUUID());
        if (s == null) return;
        boolean self = s.target.equals(player.getUUID());
        LivingEntity target = self ? player : player.server.getPlayerList().getPlayer(s.target);
        boolean seen = self ? player.isShiftKeyDown() : target != null && lookTarget(player) == target;
        if (!seen) {
            if (++s.lost > GRACE) {
                player.displayClientMessage(Component.translatable("msg.jjkdop.lost"), true);
                stop(player);
                player.stopUsingItem();
            }
            return;
        }
        s.lost = 0;
        int need = self ? SELF_TICKS : PLAYER_TICKS;
        s.progress++;
        if (s.progress % 10 == 0 && s.progress < need) {
            String bar = "■".repeat(s.progress * 10 / need) + "□".repeat(10 - s.progress * 10 / need);
            player.displayClientMessage(Component.translatable("msg.jjkdop.tracking", bar), true);
            if (!self && target instanceof ServerPlayer victim) {
                victim.displayClientMessage(Component.translatable("msg.jjkdop.watched", bar), true);
            }
        }
        if (s.progress >= need) {
            ItemStack cube = player.getUseItem();
            stop(player);
            player.stopUsingItem();
            SealService.seal(player, target, cube);
        }
    }

    public static void stop(ServerPlayer player) {
        SESSIONS.remove(player.getUUID());
    }

    @Nullable
    private static ItemStack heldCube(ServerPlayer player, SealData data) {
        if (data.isCurrent(player.getMainHandItem())) return player.getMainHandItem();
        if (data.isCurrent(player.getOffhandItem())) return player.getOffhandItem();
        return null;
    }

    @Nullable
    private static LivingEntity lookTarget(ServerPlayer player) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(RANGE));
        HitResult wall = player.level().clip(new ClipContext(start, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (wall.getType() != HitResult.Type.MISS) end = wall.getLocation();
        AABB area = new AABB(start, end).inflate(1);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, start, end, area,
                (Entity e) -> e instanceof LivingEntity l && !e.isSpectator() && SealService.canSeal(l), 0.4F);
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }
}
