package com.questboard.block;

import com.questboard.network.QuestNetworking;
import net.minecraft.block.*;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

public class NoticeBoardBlock extends BlockWithEntity {
    public static final DirectionProperty FACING = HorizontalFacingBlock.FACING;
    private static final ThreadLocal<Boolean> BREAKING = ThreadLocal.withInitial(() -> false);

    private static final VoxelShape SHAPE_NS = Block.createCuboidShape(0, 0, 5, 16, 16, 11);
    private static final VoxelShape SHAPE_EW = Block.createCuboidShape(5, 0, 0, 11, 16, 16);

    public NoticeBoardBlock(Settings settings) {
        super(settings);
        setDefaultState(getStateManager().getDefaultState().with(FACING, Direction.NORTH));
    }

    @Override
    protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
        builder.add(FACING);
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

    public static Direction getRightDirection(Direction facing) {
        return facing.rotateYCounterclockwise();
    }

    @Nullable
    @Override
    public BlockState getPlacementState(ItemPlacementContext ctx) {
        World world = ctx.getWorld();
        BlockPos origin = ctx.getBlockPos();
        Direction facing = ctx.getHorizontalPlayerFacing().getOpposite();
        Direction right = getRightDirection(facing);

        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                BlockPos target = origin.offset(right, dx).up(dy);
                if (!world.getWorldBorder().contains(target) || target.getY() >= world.getTopY() - 1) {
                    return null;
                }
                if (!world.getBlockState(target).canReplace(ctx)) {
                    return null;
                }
            }
        }
        return getDefaultState().with(FACING, facing);
    }

    @Override
    public void onPlaced(World world, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack itemStack) {
        super.onPlaced(world, pos, state, placer, itemStack);
        if (world.isClient) return;
        Direction facing = state.get(FACING);
        Direction right = getRightDirection(facing);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 0; dy <= 1; dy++) {
                if (dx == 0 && dy == 0) continue;
                BlockPos target = pos.offset(right, dx).up(dy);
                BlockState partState = ModBlocks.NOTICE_BOARD_PART_BLOCK.getDefaultState()
                        .with(NoticeBoardPartBlock.FACING, facing)
                        .with(NoticeBoardPartBlock.OFFSET_X, dx + 1)
                        .with(NoticeBoardPartBlock.OFFSET_Y, dy);
                world.setBlockState(target, partState, Block.NOTIFY_ALL);
            }
        }
        BlockEntity be = world.getBlockEntity(pos);
        if (be instanceof NoticeBoardBlockEntity board) {
            board.rollNewQuests();
        }
    }

    @Override
    public ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
        return handleInteract(world, pos, state.get(FACING), player, hit.getPos());
    }

    public static ActionResult handleInteract(World world, BlockPos masterPos, Direction facing, PlayerEntity player, Vec3d hitPos) {
        if (world.isClient) return ActionResult.SUCCESS;
        BlockEntity be = world.getBlockEntity(masterPos);
        if (!(be instanceof NoticeBoardBlockEntity board)) return ActionResult.PASS;
        board.checkResetIfNeeded();

        int slot = detectClickedSlot(hitPos, masterPos, facing, board.getQuests().size());
        world.playSound(null, masterPos, SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.BLOCKS, 0.85f, 1.0f);
        if (player instanceof ServerPlayerEntity serverPlayer) {
            QuestNetworking.sendBoardView(serverPlayer, board, slot, "", false);
        }
        return ActionResult.CONSUME;
    }

    public static int detectClickedSlot(Vec3d hitPos, BlockPos masterPos, Direction facing, int questCount) {
        double dx = hitPos.x - (masterPos.getX() + 0.5);
        double dy = hitPos.y - masterPos.getY();
        double dz = hitPos.z - (masterPos.getZ() + 0.5);

        double yawDeg = 180.0 - facing.asRotation();
        double rad = Math.toRadians(-yawDeg);
        double c = Math.cos(rad);
        double s = Math.sin(rad);

        double mx = (dx * c + dz * s) * 16.0;
        double my = dy * 16.0;
        double mz = (-dx * s + dz * c) * 16.0;

        if (mz <= 2.5 && my >= 14.5 && my <= 28.0) {
            if (mx >= 4.0 && mx <= 12.2 && questCount > 0) return 0;
            if (mx >= -3.9 && mx <= 3.9 && questCount > 1) return 1;
            if (mx >= -12.2 && mx <= -4.0 && questCount > 2) return 2;
        }
        return -1;
    }

    @Override
    public void onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
        if (!world.isClient) {
            breakWholeBoard(world, pos, state.get(FACING), !player.isCreative());
        }
        super.onBreak(world, pos, state, player);
    }

    @Override
    public void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.isOf(newState.getBlock()) && !world.isClient && !BREAKING.get()) {
            breakWholeBoard(world, pos, state.get(FACING), false);
        }
        super.onStateReplaced(state, world, pos, newState, moved);
    }

    public static void breakWholeBoard(World world, BlockPos masterPos, Direction facing, boolean dropItem) {
        if (BREAKING.get()) return;
        BREAKING.set(true);
        try {
            Direction right = getRightDirection(facing);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    BlockPos p = masterPos.offset(right, dx).up(dy);
                    BlockState bs = world.getBlockState(p);
                    if (bs.isOf(ModBlocks.NOTICE_BOARD_BLOCK) || bs.isOf(ModBlocks.NOTICE_BOARD_PART_BLOCK)) {
                        world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL | Block.SKIP_DROPS);
                    }
                }
            }
            if (dropItem) {
                ItemEntity entity = new ItemEntity(world, masterPos.getX() + 0.5, masterPos.getY() + 0.5, masterPos.getZ() + 0.5,
                        new ItemStack(ModBlocks.NOTICE_BOARD_ITEM));
                entity.setToDefaultPickupDelay();
                world.spawnEntity(entity);
            }
        } finally {
            BREAKING.set(false);
        }
    }

    @Nullable
    @Override
    public BlockEntity createBlockEntity(BlockPos pos, BlockState state) {
        return new NoticeBoardBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
        return world.isClient ? null : checkType(type, ModBlocks.NOTICE_BOARD_BE, NoticeBoardBlockEntity::serverTick);
    }
}
