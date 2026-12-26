package com.questboard.block;

import net.minecraft.block.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

public class NoticeBoardPartBlock extends Block {
    public static final DirectionProperty FACING = HorizontalFacingBlock.FACING;
    public static final IntProperty OFFSET_X = IntProperty.of("offset_x", 0, 2);
    public static final IntProperty OFFSET_Y = IntProperty.of("offset_y", 0, 1);

    private static final VoxelShape SHAPE_NS = Block.createCuboidShape(0, 0, 5, 16, 16, 11);
    private static final VoxelShape SHAPE_EW = Block.createCuboidShape(5, 0, 0, 11, 16, 16);

    public NoticeBoardPartBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState()
                .with(FACING, Direction.NORTH)
                .with(OFFSET_X, 1)
                .with(OFFSET_Y, 0));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING, OFFSET_X, OFFSET_Y);
    }

    @Override
    public BlockRenderType getRenderType(BlockState state) {
        return BlockRenderType.INVISIBLE;
    }

    @Override
    public VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        Direction f = state.get(FACING);
        return (f == Direction.NORTH || f == Direction.SOUTH) ? SHAPE_NS : SHAPE_EW;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
        return getOutlineShape(state, world, pos, context);
    }

    public static BlockPos getMasterPos(BlockPos pos, BlockState state) {
        Direction facing = state.get(FACING);
        int dx = state.get(OFFSET_X) - 1;
        int dy = state.get(OFFSET_Y);
        Direction left = NoticeBoardBlock.getRightDirection(facing).getOpposite();
        return pos.offset(left, dx).down(dy);
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        BlockPos master = getMasterPos(pos, state);
        return NoticeBoardBlock.handleInteract(world, master, state.get(FACING), player, hit.getPos());
    }

    @Override
    public void onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient) {
            BlockPos master = getMasterPos(pos, state);
            NoticeBoardBlock.breakWholeBoard(world, master, state.get(FACING), !player.isCreative());
        }
        super.onBreak(world, pos, state, player);
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient) {
            BlockPos master = getMasterPos(pos, state);
            NoticeBoardBlock.breakWholeBoard(world, master, state.get(FACING), false);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }
}
