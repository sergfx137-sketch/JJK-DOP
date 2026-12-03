package ru.jjkdop.seal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import ru.jjkdop.JjkDop;
import ru.jjkdop.content.CubeItem;
import ru.jjkdop.content.CubeKeeper;
import ru.jjkdop.content.ModContent;
import ru.jjkdop.mana.Mana;
import ru.jjkdop.mana.Techniques;

@Mod.EventBusSubscriber(modid = JjkDop.ID)
public final class ServerEvents {
    /** Раз в минуту проверяется шанс вырваться самому. */
    private static final int ROLL_PERIOD = 20 * 60;

    private ServerEvents() {}

    @SubscribeEvent
    public static void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = event.getServer();
        Unseal.serverTick(server);
        if (server.getTickCount() % 10 == 0) enforceSingleCube(server);

        SealData data = SealData.get(server);
        if (data.occupant == null || !data.occupantIsPlayer) return;
        ServerPlayer player = server.getPlayerList().getPlayer(data.occupant);
        if (player == null || !player.isAlive()) return;
        if (!SealService.isInside(player) && server.getLevel(SealService.DIMENSION) != null) {
            var box = server.getLevel(SealService.DIMENSION);
            SealService.buildBox(box);
            player.teleportTo(box, SealService.INSIDE.x, SealService.INSIDE.y, SealService.INSIDE.z,
                    player.getYRot(), player.getXRot());
        }
        player.getFoodData().setFoodLevel(20);
        data.sealedTicks++;
        data.setDirty();
        if (data.sealedTicks % ROLL_PERIOD == 0) {
            int chance = Mana.breakoutPercent(Mana.get(player));
            if (chance > 0 && player.getRandom().nextInt(100) < chance) Unseal.start(player, true);
        }
    }

    /** Во всех инвентарях может быть только один настоящий куб; копии и старые версии удаляются. */
    private static void enforceSingleCube(MinecraftServer server) {
        SealData data = SealData.get(server);
        boolean[] seen = {false};
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            check(player.getInventory(), data, seen);
            check(player.getEnderChestInventory(), data, seen);
            ItemStack carried = player.containerMenu.getCarried();
            if (carried.is(ModContent.PRISON_CUBE.get())) checkStack(carried, data, seen);
        }
    }

    private static void check(Container container, SealData data, boolean[] seen) {
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.is(ModContent.PRISON_CUBE.get())) checkStack(stack, data, seen);
        }
    }

    private static void checkStack(ItemStack stack, SealData data, boolean[] seen) {
        // Настоящий куб выдаёт только хранитель: аннулированные и выданные через /give исчезают.
        if (!data.isCurrent(stack) || seen[0]) {
            stack.setCount(0);
            return;
        }
        seen[0] = true;
        boolean wrong = data.occupant == null ? CubeItem.isFilled(stack)
                : !CubeItem.isFilled(stack) || !stack.getTag().getString(CubeItem.NAME_TAG).equals(data.occupantName);
        if (wrong) SealService.sync(stack, data);
    }

    @SubscribeEvent
    public static void itemJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof ItemEntity item
                && item.getItem().is(ModContent.PRISON_CUBE.get())) {
            item.setUnlimitedLifetime();
            item.setInvulnerable(true);
        }
    }

    /** Клик по существу с кубом в руке начинает слежение, а не обычное взаимодействие. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!stack.is(ModContent.PRISON_CUBE.get()) || CubeItem.isFilled(stack)
                || event.getTarget() instanceof CubeKeeper) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.CONSUME);
        if (event.getEntity() instanceof ServerPlayer player && !player.isUsingItem()) {
            if (stack.use(player.level(), player, event.getHand()).getResult() == InteractionResult.FAIL) {
                player.stopUsingItem();
            }
        } else if (event.getLevel().isClientSide && event.getTarget() instanceof net.minecraft.world.entity.player.Player) {
            event.getEntity().startUsingItem(event.getHand());
        }
    }

    @SubscribeEvent
    public static void attack(LivingAttackEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (SealService.isSealed(event.getEntity())) event.setCanceled(true);
        else if (event.getEntity() instanceof ServerPlayer p && Techniques.infinityActive(p)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void death(LivingDeathEvent event) {
        if (event.getEntity().level().isClientSide) return;
        if (event.getEntity() instanceof ServerPlayer p && SealService.isSealed(p)) {
            event.setCanceled(true);
            p.setHealth(p.getMaxHealth());
            return;
        }
        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer killer) {
            Mana.set(killer, Mana.get(killer) + 1);
            killer.displayClientMessage(Component.translatable("msg.jjkdop.mana", Mana.get(killer)), true);
        }
    }

    @SubscribeEvent
    public static void livingTick(LivingEvent.LivingTickEvent event) {
        Techniques.expireShadow(event.getEntity());
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            SealData data = SealData.get(player.server);
            CompoundTag place = data.pending.remove(player.getUUID());
            if (place != null) {
                data.setDirty();
                SealService.arrive(player, place);
            }
        }
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) Tracking.stop(player);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        Unseal.reset();
    }
}
