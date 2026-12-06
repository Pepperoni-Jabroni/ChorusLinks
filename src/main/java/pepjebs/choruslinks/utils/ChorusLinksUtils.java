package pepjebs.choruslinks.utils;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;
import pepjebs.choruslinks.ChorusLinksMod;
import pepjebs.choruslinks.block.ChorusLinkBlock;
import pepjebs.choruslinks.block.ChorusLinkLocationsComponent;
import pepjebs.choruslinks.item.GoldenChorusFruitItem;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.IntStream;

public class ChorusLinksUtils {

    /** A teleport destination: the Chorus Link position (null if none) and the level it is in. */
    public record LinkTarget(@Nullable BlockPos pos, ServerLevel level) {}

    public static LinkTarget doChorusFruitConsume(ItemStack stack, Level level, ServerPlayer user) {
        ServerLevel world = (ServerLevel) level;
        if (stack.getItem() instanceof GoldenChorusFruitItem && stack.hasFoil()
                && stack.has(ChorusLinksMod.GOLDEN_CHORUS_BIND_POS_TAG)) {
            String blockPosCoordsStr = stack.get(ChorusLinksMod.GOLDEN_CHORUS_BIND_POS_TAG);
            int[] blockPosCoords = Arrays.stream(blockPosCoordsStr.split(",")).flatMapToInt(
                    s -> IntStream.of(Integer.parseInt(s))).toArray();
            String boundDim = stack.get(ChorusLinksMod.GOLDEN_CHORUS_BIND_DIM_TAG);
            if (blockPosCoords.length == 3) {
                BlockPos blockPos = new BlockPos(blockPosCoords[0], blockPosCoords[1], blockPosCoords[2]);
                if (boundDim != null && !boundDim.equals(world.dimension().identifier().toString())) {
                    if (ChorusLinksMod.CONFIG != null && !ChorusLinksMod.CONFIG.enableEnchantedInterDimensionTeleport) {
                        return new LinkTarget(doChorusLinkSearch(stack, world, user), world);
                    }
                    // We need to set the destination dimension
                    ServerLevel destWorld = null;
                    for (ServerLevel w : world.getServer().getAllLevels()) {
                        if (w.dimension().identifier().toString().equals(boundDim)) {
                            destWorld = w;
                            break;
                        }
                    }
                    if (destWorld == null) {
                        return new LinkTarget(doChorusLinkSearch(stack, world, user), world);
                    }
                    world = destWorld;
                }
                world.getChunk(blockPos.getX() >> 4, blockPos.getZ() >> 4);
                if (world.getBlockState(blockPos).getBlock() instanceof ChorusLinkBlock) {
                    return new LinkTarget(blockPos, world);
                }
            }
        }
        return new LinkTarget(doChorusLinkSearch(stack, world, user), world);
    }

    @Nullable
    public static BlockPos doChorusLinkSearch(ItemStack stack, ServerLevel world, ServerPlayer user) {
        int radius = ChorusLinksMod.CONFIG == null ? 128 : ChorusLinksMod.CONFIG.baseChorusFruitLinkRadius;
        boolean useRadius = true;
        if (stack.getItem() instanceof GoldenChorusFruitItem) {
            radius *= stack.hasFoil()
                    ? ChorusLinksMod.CONFIG.enchantGoldenChorusFruitRadiusMultiplier
                    : ChorusLinksMod.CONFIG.goldenChorusFruitRadiusMultiplier;
            if (radius < 0) {
                useRadius = false;
            }
        }
        Set<GlobalPos> allLinks = ChorusLinkLocationsComponent.get(world).getChorusLinkPositions();
        BlockPos nearestChorusLink = null;
        double nearestSoFar = Double.MAX_VALUE;
        for (BlockPos targetPos : allLinks.stream()
                .filter(p -> p.dimension() == world.dimension())
                .map(GlobalPos::pos).toList()) {
            if (ChorusLinksMod.CONFIG.enableObstructionReselection &&
                    (world.getBlockState(targetPos.above()).getBlock() != Blocks.AIR
                    || world.getBlockState(targetPos.above().above()).getBlock() != Blocks.AIR))
                continue;
            if (ChorusLinksMod.CONFIG.enableRedstonePowerDeselection
                    && (world.getDirectSignalTo(targetPos) != 0))
                continue;
            if (!useRadius || targetPos.closerToCenterThan(user.position(), radius)) {
                double playerDist = targetPos.distToCenterSqr(user.position());
                if (world.getBlockState(targetPos).getBlock() instanceof ChorusLinkBlock && nearestSoFar > playerDist) {
                    nearestChorusLink = targetPos;
                    nearestSoFar = playerDist;
                }
            }
        }
        return nearestChorusLink;
    }

    public static boolean doesBoundPosEqualBlockPos(ItemStack stack, BlockPos pos) {
        if (stack.getItem() instanceof GoldenChorusFruitItem && stack.hasFoil()
                && stack.has(ChorusLinksMod.GOLDEN_CHORUS_BIND_POS_TAG)) {
            String blockPosStr = stack.get(ChorusLinksMod.GOLDEN_CHORUS_BIND_POS_TAG);
            int[] blockPos = Arrays.stream(blockPosStr.split(",")).flatMapToInt(
                    s -> IntStream.of(Integer.parseInt(s))).toArray();
            if (blockPos.length == 3) {
                return blockPos[0] == pos.getX() && blockPos[1] == pos.getY() && blockPos[2] == pos.getZ();
            }
        }
        return false;
    }

    public static void doChorusLinkTeleport(ItemStack usingStack, ServerLevel world, ServerPlayer user, BlockPos blockPos) {
        if (ChorusLinksMod.CONFIG != null && ChorusLinksMod.CONFIG.limitUnboundChorusFruitsToTheEnd
                && user.level().dimension() != Level.END
                && !usingStack.has(ChorusLinksMod.GOLDEN_CHORUS_BIND_DIM_TAG)) {
            doVanillaChorusFruitConsumption(usingStack, world, user);
            user.getCooldowns().addCooldown(usingStack, 20);
            return;
        }
        if (user.isPassenger()) {
            user.stopRiding();
        }
        double x = blockPos.getX() + 0.5, y = blockPos.getY() + 1.0, z = blockPos.getZ() + 0.5;
        boolean teleported;
        if (world.dimension() != user.level().dimension()) {
            // Cross-dimension (Enchanted Golden Chorus Fruit bound to a link in another dimension)
            teleported = user.teleportTo(world, x, y, z, Set.of(), user.getYRot(), user.getXRot(), true);
        } else {
            teleported = user.randomTeleport(x, y, z, true, BlockTags.CONSUMABLE_DOES_NOT_TELEPORT_TO);
        }
        if (teleported) {
            SoundEvent soundEvent = SoundEvents.CHORUS_FRUIT_TELEPORT;
            world.playSound(null, user.getX(), user.getY(), user.getZ(), soundEvent, SoundSource.PLAYERS, 1.0F, 1.0F);
            user.playSound(soundEvent, 1.0F, 1.0F);
        } else {
            doVanillaChorusFruitConsumption(usingStack, world, user);
        }
        user.getCooldowns().addCooldown(usingStack, 20);
    }

    public static void doVanillaChorusFruitConsumption(ItemStack stack, Level world, ServerPlayer user) {
        double d = user.getX();
        double e = user.getY();
        double f = user.getZ();

        for (int i = 0; i < 16; ++i) {
            double g = user.getX() + (user.getRandom().nextDouble() - 0.5D) * 16.0D;
            double h = Mth.clamp(user.getY() + (double) (user.getRandom().nextInt(16) - 8),
                    world.getMinY(), world.getMinY() + ((ServerLevel) world).getLogicalHeight() - 1);
            double j = user.getZ() + (user.getRandom().nextDouble() - 0.5D) * 16.0D;
            if (user.isPassenger()) {
                user.stopRiding();
            }

            if (user.randomTeleport(g, h, j, true, BlockTags.CONSUMABLE_DOES_NOT_TELEPORT_TO)) {
                SoundEvent soundEvent = SoundEvents.CHORUS_FRUIT_TELEPORT;
                world.playSound(null, d, e, f, soundEvent, SoundSource.PLAYERS, 1.0F, 1.0F);
                user.playSound(soundEvent, 1.0F, 1.0F);
                break;
            }
        }

        // We need "stack" instead of "this"
        user.getCooldowns().addCooldown(stack, 20);
    }
}
