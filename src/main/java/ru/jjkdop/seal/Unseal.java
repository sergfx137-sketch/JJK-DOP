package ru.jjkdop.seal;

import net.minecraft.advancements.Advancement;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import ru.jjkdop.JjkDop;
import ru.jjkdop.content.ModContent;

import javax.annotation.Nullable;
import java.util.UUID;

/** Анимация самостоятельного или принудительного распечатывания (3 секунды). */
public final class Unseal {
    private static final int LENGTH = 60;
    @Nullable private static UUID who;
    private static boolean reward;
    private static int tick;

    private Unseal() {}

    public static boolean start(ServerPlayer player, boolean withReward) {
        if (who != null || !SealService.isSealed(player)) return false;
        who = player.getUUID();
        reward = withReward;
        tick = 0;
        title(player, "title.jjkdop.breaking");
        return true;
    }

    public static void reset() {
        who = null;
    }

    public static void serverTick(MinecraftServer server) {
        if (who == null) return;
        ServerPlayer player = server.getPlayerList().getPlayer(who);
        if (player == null || !SealService.isSealed(player)) {
            who = null;
            return;
        }
        ServerLevel level = player.serverLevel();
        double radius = 2.5 * (1 - (double) tick / LENGTH) + 0.4;
        for (int i = 0; i < 4; i++) {
            double angle = tick * 0.35 + i * Math.PI / 2;
            level.sendParticles(ParticleTypes.END_ROD, player.getX() + Math.cos(angle) * radius,
                    player.getY() + tick * 0.04, player.getZ() + Math.sin(angle) * radius, 2, 0, 0, 0, 0);
        }
        if (tick % 10 == 0) {
            level.playSound(null, player.blockPosition(), SoundEvents.RESPAWN_ANCHOR_CHARGE, SoundSource.PLAYERS,
                    1.0F, 0.6F + tick / 60.0F);
        }
        if (++tick < LENGTH) return;

        who = null;
        SealService.burst(level, player.position());
        if (!SealService.releaseToOrigin(server)) return;
        ServerLevel now = player.serverLevel();
        now.sendParticles(ParticleTypes.EXPLOSION_EMITTER, player.getX(), player.getY() + 1, player.getZ(), 1, 0, 0, 0, 0);
        now.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1, player.getZ(), 200, 0.5, 1, 0.5, 0.6);
        now.playSound(null, player.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        title(player, "title.jjkdop.free");
        if (reward) reward(player);
    }

    private static void reward(ServerPlayer player) {
        Advancement advancement = player.server.getAdvancements().getAdvancement(JjkDop.id("strongest"));
        if (advancement != null) {
            for (String criterion : player.getAdvancements().getOrStartProgress(advancement).getRemainingCriteria()) {
                player.getAdvancements().award(advancement, criterion);
            }
        }
        SealService.give(player, new ItemStack(ModContent.TECHNIQUE_BOOK.get()));
        player.server.getPlayerList().broadcastSystemMessage(
                Component.translatable("msg.jjkdop.broke_free", player.getDisplayName()), false);
    }

    private static void title(ServerPlayer player, String key) {
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable(key)));
    }
}
