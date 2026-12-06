package pepjebs.choruslinks.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import pepjebs.choruslinks.ChorusLinksMod;
import pepjebs.choruslinks.block.ChorusLinkBlock;
import pepjebs.choruslinks.utils.ChorusLinksUtils;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class GoldenChorusFruitItem extends Item {

    public static String GOLDEN_CHORUS_BIND_POS_TAG = "bound_pos";
    public static String GOLDEN_CHORUS_BIND_DIM_TAG = "bound_dim";

    public GoldenChorusFruitItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        // Eating always decrements the ItemStack by 1, but Enchanted Golden Chorus Fruits
        // should be damaged instead
        if (level.isClientSide()) return stack;
        if (!(user instanceof ServerPlayer serverPlayer)) return stack;
        var targetChorusLink = ChorusLinksUtils.doChorusFruitConsume(stack, level, serverPlayer);
        if (targetChorusLink.pos() != null) {
            if (!ChorusLinksUtils.doesBoundPosEqualBlockPos(stack, targetChorusLink.pos())) {
                stack.remove(ChorusLinksMod.GOLDEN_CHORUS_BIND_POS_TAG);
                stack.remove(ChorusLinksMod.GOLDEN_CHORUS_BIND_DIM_TAG);
            }
            ChorusLinksUtils.doChorusLinkTeleport(stack, targetChorusLink.level(), serverPlayer, targetChorusLink.pos());
        } else {
            stack.remove(ChorusLinksMod.GOLDEN_CHORUS_BIND_POS_TAG);
            stack.remove(ChorusLinksMod.GOLDEN_CHORUS_BIND_DIM_TAG);
            ChorusLinksUtils.doVanillaChorusFruitConsumption(stack, level, serverPlayer);
        }
        level.playSound(null, user.getX(), user.getY(), user.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.NEUTRAL,
                1.0F, 1.0F + (level.getRandom().nextFloat() - level.getRandom().nextFloat()) * 0.4F);
        user.gameEvent(GameEvent.EAT);
        var food = stack.get(DataComponents.FOOD);
        if (food != null) {
            serverPlayer.getFoodData().eat(food);
        }
        if (!serverPlayer.isCreative()) {
            if (stack.isDamageableItem()) {
                stack.hurtAndBreak(1, serverPlayer, serverPlayer.getUsedItemHand());
            } else {
                stack.shrink(1);
            }
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        if (!isFoil(stack)) {
            return;
        }
        if (stack.has(ChorusLinksMod.GOLDEN_CHORUS_BIND_POS_TAG)) {
            String blockPosStr = stack.get(ChorusLinksMod.GOLDEN_CHORUS_BIND_POS_TAG);
            int[] blockPos = Arrays.stream(blockPosStr.split(",")).flatMapToInt(
                    s -> IntStream.of(Integer.parseInt(s))).toArray();
            if (blockPos.length == 3) {
                tooltip.accept(Component.translatable(
                        "item.chorus_links.tooltip.golden_chorus_fruit.bound_1",
                        blockPos[0], blockPos[1], blockPos[2]
                ).withStyle(ChatFormatting.GRAY));
            }
            String boundDim = stack.get(ChorusLinksMod.GOLDEN_CHORUS_BIND_DIM_TAG);
            if (boundDim != null && !boundDim.isEmpty()) {
                String[] parts = boundDim.split(":");
                if (parts.length >= 2) {
                    tooltip.accept(Component.translatable(
                            "item.chorus_links.tooltip.golden_chorus_fruit.bound_2",
                            Arrays.stream(parts[1].split("_"))
                                    .map(str -> str.substring(0, 1).toUpperCase() + str.substring(1))
                                    .collect(Collectors.joining(" "))
                    ).withStyle(ChatFormatting.GRAY));
                }
            }
        } else {
            tooltip.accept(Component.translatable("item.chorus_links.tooltip.golden_chorus_fruit.unbound")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.getItem().getDescriptionId().contains("enchanted");
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (isFoil(context.getItemInHand())) {
            BlockPos pos = context.getClickedPos();
            BlockState state = context.getLevel().getBlockState(pos);
            if (state.getBlock() instanceof ChorusLinkBlock) {
                context.getItemInHand().set(
                        ChorusLinksMod.GOLDEN_CHORUS_BIND_POS_TAG,
                        "%d,%d,%d".formatted(pos.getX(), pos.getY(), pos.getZ()));
                context.getItemInHand().set(
                        ChorusLinksMod.GOLDEN_CHORUS_BIND_DIM_TAG,
                        context.getLevel().dimension().identifier().toString());
                return InteractionResult.SUCCESS;
            }
        }
        return super.useOn(context);
    }
}
