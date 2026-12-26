package com.questboard.command;

import com.mojang.brigadier.CommandDispatcher;
import com.questboard.block.ModBlocks;
import com.questboard.block.NoticeBoardBlockEntity;
import com.questboard.block.NoticeBoardPartBlock;
import com.questboard.quest.PlayerQuestEntry;
import com.questboard.quest.PlayerQuestState;
import com.questboard.quest.QuestDefinition;
import com.questboard.quest.QuestRegistry;
import com.questboard.quest.QuestService;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.UUID;

public class QuestBoardCommand {

    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(CommandManager.literal("questboard")
                .then(CommandManager.literal("reset")
                        .requires(src -> src.hasPermissionLevel(2))
                        .executes(ctx -> {
                            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                            NoticeBoardBlockEntity board = findLookedBoard(player);
                            if (board == null) {
                                ctx.getSource().sendError(Text.literal("Hãy nhìn thẳng vào Bảng Nhiệm Vụ (trong 10 block)!"));
                                return 0;
                            }
                            board.rollNewQuests();
                            ctx.getSource().sendFeedback(() -> Text.literal("Đã reset và dán lại " + board.getQuests().size() + " nhiệm vụ mới!").formatted(Formatting.GREEN), true);
                            return 1;
                        }))
                .then(CommandManager.literal("info")
                        .executes(ctx -> {
                            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                            NoticeBoardBlockEntity board = findLookedBoard(player);
                            if (board == null) {
                                ctx.getSource().sendError(Text.literal("Hãy nhìn thẳng vào Bảng Nhiệm Vụ (trong 10 block)!"));
                                return 0;
                            }
                            long remSec = Math.max(0L, (board.getNextResetEpochMs() - System.currentTimeMillis()) / 1000L);
                            long h = remSec / 3600L;
                            long m = (remSec % 3600L) / 60L;
                            long s = remSec % 60L;
                            ctx.getSource().sendFeedback(() -> Text.literal(
                                    String.format("Số tờ đang dán: %d | Làm mới sau: %02d:%02d:%02d", board.getQuests().size(), h, m, s)
                            ).formatted(Formatting.GOLD), false);
                            return 1;
                        }))
                .then(CommandManager.literal("log")
                        .executes(ctx -> {
                            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                            Map<UUID, PlayerQuestEntry> active = PlayerQuestState.get(player.getServer()).getActive(player.getUuid());
                            if (active.isEmpty()) {
                                ctx.getSource().sendFeedback(() -> Text.literal("Bạn chưa nhận nhiệm vụ nào.").formatted(Formatting.GRAY), false);
                                return 1;
                            }
                            ctx.getSource().sendFeedback(() -> Text.literal("=== Nhật Ký Nhiệm Vụ (" + active.size() + ") ===").formatted(Formatting.GOLD), false);
                            for (PlayerQuestEntry e : active.values()) {
                                QuestDefinition def = QuestRegistry.getById(e.questId);
                                boolean ready = def != null && QuestService.isReadyToTurnIn(player, e, def);
                                String status = ready ? " [SẴN SÀNG TRẢ]" : "";
                                ctx.getSource().sendFeedback(() -> Text.literal("• [" + e.rank.getCode() + "] " + e.title + status)
                                        .formatted(ready ? Formatting.GREEN : Formatting.YELLOW), false);
                            }
                            return 1;
                        }))
                .then(CommandManager.literal("check")
                        .executes(ctx -> {
                            ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                            QuestService.checkAllPlayersBiomes(player.getServer());
                            ctx.getSource().sendFeedback(() -> Text.literal("Đã kiểm tra điều kiện manh mối vùng đất!").formatted(Formatting.AQUA), false);
                            return 1;
                        }))
        );
    }

    private static NoticeBoardBlockEntity findLookedBoard(ServerPlayerEntity player) {
        HitResult hit = player.raycast(10.0, 0.0f, false);
        if (hit instanceof BlockHitResult bhr && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = bhr.getBlockPos();
            BlockState st = player.getWorld().getBlockState(pos);
            if (st.isOf(ModBlocks.NOTICE_BOARD_PART_BLOCK)) {
                pos = NoticeBoardPartBlock.getMasterPos(pos, st);
            }
            BlockEntity be = player.getWorld().getBlockEntity(pos);
            if (be instanceof NoticeBoardBlockEntity board) return board;
        }
        return null;
    }
}
