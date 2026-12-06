package pepjebs.choruslinks.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import pepjebs.choruslinks.ChorusLinksMod;

public class ChorusLinkBlock extends BaseEntityBlock {

    public ChorusLinkBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        var blockstate = super.playerWillDestroy(level, pos, state, player);
        if (level instanceof ServerLevel serverLevel) {
            ChorusLinkLocationsComponent.get(serverLevel).getChorusLinkPositions()
                    .remove(GlobalPos.of(level.dimension(), pos));
        }
        return blockstate;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChorusLinkBlockEntity(ChorusLinksMod.CHORUS_LINK_ENTITY_TYPE, pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) {
            return null;
        }
        return createTickerHelper(type, ChorusLinksMod.CHORUS_LINK_ENTITY_TYPE, ChorusLinkBlockEntity::tick);
    }
}
