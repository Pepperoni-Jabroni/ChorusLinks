package pepjebs.choruslinks.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import pepjebs.choruslinks.ChorusLinksMod;

public class ChorusLinkBlockEntity extends BlockEntity {

    public ChorusLinkBlockEntity(BlockPos pos, BlockState state) {
        super(ChorusLinksMod.CHORUS_LINK_ENTITY_TYPE, pos, state);
    }

    public ChorusLinkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, ChorusLinkBlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        // Self-registers so links placed before the component existed (or lost from it) are found again
        var positions = ChorusLinkLocationsComponent.get(serverLevel).getChorusLinkPositions();
        GlobalPos queryPos = GlobalPos.of(level.dimension(), pos);
        if (!positions.contains(queryPos)) {
            positions.add(queryPos);
        }
    }
}
