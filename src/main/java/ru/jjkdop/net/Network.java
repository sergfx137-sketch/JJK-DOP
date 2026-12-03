package ru.jjkdop.net;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import ru.jjkdop.JjkDop;
import ru.jjkdop.content.ModContent;
import ru.jjkdop.mana.Techniques;

import java.util.Optional;

public final class Network {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            JjkDop.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record ChooseTechnique(int index) {}

    private Network() {}

    public static void register() {
        CHANNEL.registerMessage(0, ChooseTechnique.class,
                (msg, buf) -> buf.writeVarInt(msg.index()),
                buf -> new ChooseTechnique(buf.readVarInt()),
                (msg, ctx) -> {
                    ctx.get().enqueueWork(() -> {
                        ServerPlayer player = ctx.get().getSender();
                        if (player != null && (player.getMainHandItem().is(ModContent.TECHNIQUE_BOOK.get())
                                || player.getOffhandItem().is(ModContent.TECHNIQUE_BOOK.get()))) {
                            Techniques.choose(player, msg.index());
                        }
                    });
                    ctx.get().setPacketHandled(true);
                },
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }
}
