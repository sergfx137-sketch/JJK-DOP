package ru.jjkdop.content;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import ru.jjkdop.seal.SealData;
import ru.jjkdop.seal.SealService;
import ru.jjkdop.seal.Tracking;

import javax.annotation.Nullable;
import java.util.List;

/** Куб-тюрьма. Это обычный предмет, поэтому поставить его как блок нельзя. */
public class CubeItem extends Item {
    public static final String ID_TAG = "CubeId";
    public static final String NAME_TAG = "Occupant";

    public CubeItem(Properties properties) {
        super(properties);
    }

    /** ПКМ по блоку заполненным кубом освобождает пленника на этом блоке. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!isFilled(context.getItemInHand())) return InteractionResult.PASS;
        if (level instanceof ServerLevel server && context.getPlayer() instanceof ServerPlayer player) {
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            SealService.releaseAt(player, server, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (isFilled(stack)) return InteractionResultHolder.pass(stack);
        if (player instanceof ServerPlayer sp && !Tracking.start(sp)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (user instanceof ServerPlayer player) Tracking.tick(player);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int timeLeft) {
        if (user instanceof ServerPlayer player) Tracking.stop(player);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (entity.level() instanceof ServerLevel level) {
            if (!SealData.get(level.getServer()).isCurrent(stack)) {
                entity.discard();
                return true;
            }
            if (entity.getY() < level.getMinBuildHeight() - 8) {
                BlockPos spawn = level.getServer().overworld().getSharedSpawnPos();
                SealService.rescue(entity, spawn);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    public static boolean isFilled(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(NAME_TAG);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return isFilled(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        if (isFilled(stack)) {
            lines.add(Component.translatable("tooltip.jjkdop.filled", stack.getTag().getString(NAME_TAG))
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            lines.add(Component.translatable("tooltip.jjkdop.empty").withStyle(ChatFormatting.GRAY));
        }
    }
}
