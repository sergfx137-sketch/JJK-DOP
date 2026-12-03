package ru.jjkdop.mana;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.Vec3;
import ru.jjkdop.content.CubeKeeper;
import ru.jjkdop.seal.SealService;

import javax.annotation.Nullable;
import java.util.List;

/** Техники из книги. Сила растёт вместе с уровнем маны. */
public final class Techniques {
    private static final String CHOICE = "JjkDopTechnique";
    private static final String INFINITY_UNTIL = "JjkDopInfinity";
    private static final String SHADOW_UNTIL = "JjkDopShadowUntil";

    private Techniques() {}

    public static void choose(ServerPlayer player, int index) {
        if (index < 0 || index >= Technique.values().length) return;
        Mana.persisted(player).putString(CHOICE, Technique.values()[index].name());
        player.sendSystemMessage(Component.translatable("msg.jjkdop.chosen",
                Component.translatable("technique.jjkdop." + Technique.values()[index].key)));
    }

    @Nullable
    private static Technique chosen(ServerPlayer player) {
        String name = Mana.persisted(player).getString(CHOICE);
        for (Technique t : Technique.values()) if (t.name().equals(name)) return t;
        return null;
    }

    public static void cast(ServerPlayer player, Item book) {
        Technique technique = chosen(player);
        if (technique == null) {
            player.displayClientMessage(Component.translatable("msg.jjkdop.choose_first"), true);
            return;
        }
        if (player.getCooldowns().isOnCooldown(book) || player.level().dimension() == SealService.DIMENSION) return;
        ServerLevel level = player.serverLevel();
        float power = 6 + Math.min(30, Mana.get(player) / 25.0F);
        boolean used = switch (technique) {
            case INFINITY -> {
                player.getPersistentData().putLong(INFINITY_UNTIL, level.getGameTime() + 8 * 20);
                level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1, player.getZ(), 60, 1, 1, 1, 0.02);
                yield true;
            }
            case SHRINE -> {
                Vec3 look = player.getLookAngle();
                for (LivingEntity e : around(player, 8)) {
                    Vec3 to = e.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize();
                    if (to.dot(look) > 0.7 && player.hasLineOfSight(e)) {
                        e.hurt(level.damageSources().playerAttack(player), power);
                        level.sendParticles(ParticleTypes.SWEEP_ATTACK, e.getX(), e.getY() + 1, e.getZ(), 5, 0.5, 0.5, 0.5, 0);
                    }
                }
                yield true;
            }
            case TEN_SHADOWS -> {
                for (int i = -1; i <= 1; i += 2) {
                    Wolf wolf = EntityType.WOLF.create(level);
                    if (wolf == null) continue;
                    wolf.moveTo(player.getX() + i, player.getY(), player.getZ(), player.getYRot(), 0);
                    wolf.tame(player);
                    wolf.setCustomName(Component.translatable("entity.jjkdop.shadow_dog"));
                    wolf.getPersistentData().putLong(SHADOW_UNTIL, level.getGameTime() + 30 * 20);
                    level.addFreshEntity(wolf);
                    level.sendParticles(ParticleTypes.SQUID_INK, wolf.getX(), wolf.getY(), wolf.getZ(), 30, 0.3, 0.3, 0.3, 0.05);
                }
                yield true;
            }
            case BLOOD -> {
                LivingEntity target = aimed(player, 24);
                line(level, player, 24, ParticleTypes.DAMAGE_INDICATOR);
                if (target != null) target.hurt(level.damageSources().playerAttack(player), power * 1.2F);
                yield true;
            }
            case BOOGIE -> {
                LivingEntity target = aimed(player, 24);
                if (target == null || SealService.isSealed(target)) yield false;
                Vec3 mine = player.position();
                Vec3 theirs = target.position();
                target.teleportTo(mine.x, mine.y, mine.z);
                player.teleportTo(theirs.x, theirs.y, theirs.z);
                level.playSound(null, player.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1, 1);
                yield true;
            }
            case CURSED_SPEECH -> {
                for (LivingEntity e : around(player, 10)) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 6), player);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 2), player);
                }
                level.playSound(null, player.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.6F, 1.5F);
                yield true;
            }
        };
        if (used) player.getCooldowns().addCooldown(book, technique.cooldownSeconds * 20);
    }

    public static boolean infinityActive(ServerPlayer player) {
        long until = player.getPersistentData().getLong(INFINITY_UNTIL);
        long now = player.level().getGameTime();
        return until > now && until - now <= 8 * 20;
    }

    public static void expireShadow(LivingEntity entity) {
        if (entity.level() instanceof ServerLevel level && entity instanceof Wolf
                && entity.getPersistentData().contains(SHADOW_UNTIL)
                && level.getGameTime() >= entity.getPersistentData().getLong(SHADOW_UNTIL)) {
            level.sendParticles(ParticleTypes.SQUID_INK, entity.getX(), entity.getY(), entity.getZ(), 20, 0.3, 0.3, 0.3, 0.05);
            entity.discard();
        }
    }

    private static List<LivingEntity> around(ServerPlayer player, double radius) {
        return player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius),
                e -> e != player && e.isAlive() && !(e instanceof CubeKeeper) && !e.isAlliedTo(player)
                        && !(e instanceof Wolf w && w.isOwnedBy(player)));
    }

    @Nullable
    private static LivingEntity aimed(ServerPlayer player, double range) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(range));
        LivingEntity best = null;
        for (LivingEntity e : around(player, range)) {
            if (e.getBoundingBox().inflate(0.4).clip(start, end).isPresent() && player.hasLineOfSight(e)
                    && (best == null || e.distanceToSqr(player) < best.distanceToSqr(player))) {
                best = e;
            }
        }
        return best;
    }

    private static void line(ServerLevel level, ServerPlayer player, int length, ParticleOptions particle) {
        for (int i = 2; i < length; i++) {
            Vec3 p = player.getEyePosition().add(player.getLookAngle().scale(i));
            level.sendParticles(particle, p.x, p.y - 0.2, p.z, 1, 0, 0, 0, 0);
        }
    }
}
