package com.qweasd.seasongreenhouse.content.block;

import com.qweasd.seasongreenhouse.SeasonGreenhouse;
import com.qweasd.seasongreenhouse.content.block.entity.GreenhouseControllerBlockEntity;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseDetector;
import com.qweasd.seasongreenhouse.greenhouse.GreenhouseEnvironmentManager;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.phys.BlockHitResult;

public class GreenhouseControllerBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<GreenhouseControllerBlock> CODEC = simpleCodec(GreenhouseControllerBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public GreenhouseControllerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(BlockStateProperties.ENABLED, false));
    }

    @Override
    public MapCodec<GreenhouseControllerBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BlockStateProperties.ENABLED);
    }

    @Override
    public void setPlacedBy(
        Level level,
        BlockPos pos,
        BlockState state,
        LivingEntity placer,
        ItemStack stack
    ) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            var interior = GreenhouseDetector.detectControllerInterior(level, pos);
            if (GreenhouseEnvironmentManager.isClaimedByOther(level, pos, interior)) {
                level.destroyBlock(pos, true, placer);
                return;
            }
            updateEnabledState(level, pos);
        }
    }

    private void updateEnabledState(Level level, BlockPos pos) {
        BlockState currentState = level.getBlockState(pos);
        if (!currentState.is(this)) {
            return;
        }

        boolean greenhouse;
        BlockEntity blockEntity = level.getBlockEntity(pos);
        if (level instanceof ServerLevel serverLevel
            && blockEntity instanceof GreenhouseControllerBlockEntity controller) {
            controller.refresh(serverLevel);
            greenhouse = controller.isActive();
        } else {
            greenhouse = GreenhouseDetector.isControllerGreenhouse(level, pos);
        }
        if (currentState.getValue(BlockStateProperties.ENABLED) != greenhouse) {
            level.setBlock(
                pos,
                currentState.setValue(BlockStateProperties.ENABLED, greenhouse),
                Block.UPDATE_ALL
            );
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GreenhouseControllerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
        Level level,
        BlockState state,
        BlockEntityType<T> type
    ) {
        if (level.isClientSide || type != SeasonGreenhouse.GREENHOUSE_CONTROLLER_BLOCK_ENTITY.get()) {
            return null;
        }
        return (tickerLevel, pos, tickerState, blockEntity) ->
            GreenhouseControllerBlockEntity.serverTick(
                tickerLevel,
                pos,
                tickerState,
                (GreenhouseControllerBlockEntity) blockEntity
            );
    }

    @Override
    protected InteractionResult useWithoutItem(
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        BlockHitResult hit
    ) {
        if (!level.isClientSide
            && player instanceof ServerPlayer serverPlayer
            && level.getBlockEntity(pos) instanceof GreenhouseControllerBlockEntity controller) {
            serverPlayer.openMenu(controller, pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (level.getBlockEntity(pos) instanceof GreenhouseControllerBlockEntity controller) {
                Containers.dropContents(level, pos, controller);
                GreenhouseEnvironmentManager.remove(level, pos);
            }
            super.onRemove(state, level, pos, newState, movedByPiston);
        }
    }
}
