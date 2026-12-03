package ru.jjkdop.seal;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.jjkdop.JjkDop;
import ru.jjkdop.mana.Mana;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

@Mod.EventBusSubscriber(modid = JjkDop.ID)
public final class Commands {
    private Commands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        var dispatcher = event.getDispatcher();
        // /123 — админ насильно распечатывает себя (или указанного игрока)
        dispatcher.register(literal("123").requires(s -> s.hasPermission(2))
                .executes(c -> force(c.getSource(), c.getSource().getPlayerOrException()))
                .then(argument("player", EntityArgument.player())
                        .executes(c -> force(c.getSource(), EntityArgument.getPlayer(c, "player")))));

        // /jjkfree — выйти из куба, если запечатал себя сам
        dispatcher.register(literal("jjkfree").executes(c -> {
            ServerPlayer p = c.getSource().getPlayerOrException();
            if (!SealService.isSealed(p) || !SealData.get(p.server).selfSealed) {
                return fail(c.getSource(), "msg.jjkdop.not_self");
            }
            return Unseal.start(p, false) ? 1 : 0;
        }));

        dispatcher.register(literal("jjkmana")
                .executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    c.getSource().sendSuccess(() -> Component.translatable("msg.jjkdop.mana", Mana.get(p)), false);
                    return Mana.get(p);
                })
                .then(literal("set").requires(s -> s.hasPermission(2))
                        .then(argument("player", EntityArgument.player())
                                .then(argument("value", IntegerArgumentType.integer(0, Mana.MAX))
                                        .executes(c -> setMana(c.getSource(), EntityArgument.getPlayer(c, "player"),
                                                IntegerArgumentType.getInteger(c, "value"))))))
                .then(literal("add").requires(s -> s.hasPermission(2))
                        .then(argument("player", EntityArgument.player())
                                .then(argument("value", IntegerArgumentType.integer(-Mana.MAX, Mana.MAX))
                                        .executes(c -> {
                                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                            return setMana(c.getSource(), p,
                                                    Mana.get(p) + IntegerArgumentType.getInteger(c, "value"));
                                        })))));

        // /jjkcube reset — если куб потерян: старый исчезнет, хранитель сможет выдать новый
        dispatcher.register(literal("jjkcube").requires(s -> s.hasPermission(2))
                .then(literal("reset").executes(c -> {
                    SealData data = SealData.get(c.getSource().getServer());
                    data.cubeId = null;
                    data.setDirty();
                    c.getSource().getServer().getPlayerList().getPlayers().forEach(p ->
                            p.getInventory().clearOrCountMatchingItems(
                                    s -> s.is(ru.jjkdop.content.ModContent.PRISON_CUBE.get()), -1,
                                    p.inventoryMenu.getCraftSlots()));
                    c.getSource().sendSuccess(() -> Component.translatable("msg.jjkdop.reset"), true);
                    return 1;
                })));
    }

    private static int force(CommandSourceStack source, ServerPlayer player) throws CommandSyntaxException {
        if (!Unseal.start(player, false)) return fail(source, "msg.jjkdop.not_sealed");
        return 1;
    }

    private static int setMana(CommandSourceStack source, ServerPlayer player, int value) {
        Mana.set(player, value);
        source.sendSuccess(() -> Component.translatable("msg.jjkdop.mana_set", player.getDisplayName(), Mana.get(player)), true);
        return Mana.get(player);
    }

    private static int fail(CommandSourceStack source, String key) {
        source.sendFailure(Component.translatable(key));
        return 0;
    }
}
