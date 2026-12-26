package com.questboard.network;

import com.questboard.NoticeBoardQuestsMod;
import com.questboard.block.NoticeBoardBlockEntity;
import com.questboard.quest.QuestService;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public class QuestNetworking {
    public static final Identifier OPEN_BOARD_S2C = new Identifier(NoticeBoardQuestsMod.MOD_ID, "open_board");

    public static final Identifier ACCEPT_QUEST_C2S = new Identifier(NoticeBoardQuestsMod.MOD_ID, "accept_quest");
    public static final Identifier ABANDON_QUEST_C2S = new Identifier(NoticeBoardQuestsMod.MOD_ID, "abandon_quest");
    public static final Identifier TURN_IN_QUEST_C2S = new Identifier(NoticeBoardQuestsMod.MOD_ID, "turn_in_quest");
    public static final Identifier SUBMIT_RIDDLE_C2S = new Identifier(NoticeBoardQuestsMod.MOD_ID, "submit_riddle");

    public static void sendBoardView(ServerPlayerEntity player, NoticeBoardBlockEntity board,
                                     int initialSlot, String feedback, boolean feedbackError) {
        BoardViewData data = QuestService.buildBoardView(player, board, initialSlot, feedback, feedbackError);
        PacketByteBuf buf = PacketByteBufs.create();
        data.write(buf);
        ServerPlayNetworking.send(player, OPEN_BOARD_S2C, buf);
    }

    public static void registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(ACCEPT_QUEST_C2S, (server, player, handler, buf, responseSender) -> {
            BlockPos pos = buf.readBlockPos();
            int slot = buf.readInt();
            server.execute(() -> {
                NoticeBoardBlockEntity board = getValidBoard(player, pos);
                if (board == null) return;
                String err = QuestService.acceptQuest(player, board, slot);
                sendBoardView(player, board, slot, err != null ? err : "Đã nhận nhiệm vụ!", err != null);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(ABANDON_QUEST_C2S, (server, player, handler, buf, responseSender) -> {
            BlockPos pos = buf.readBlockPos();
            int slot = buf.readInt();
            server.execute(() -> {
                NoticeBoardBlockEntity board = getValidBoard(player, pos);
                if (board == null) return;
                String err = QuestService.abandonQuest(player, board, slot);
                sendBoardView(player, board, slot, err != null ? err : "Đã hủy nhiệm vụ.", err != null);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(TURN_IN_QUEST_C2S, (server, player, handler, buf, responseSender) -> {
            BlockPos pos = buf.readBlockPos();
            int slot = buf.readInt();
            server.execute(() -> {
                NoticeBoardBlockEntity board = getValidBoard(player, pos);
                if (board == null) return;
                String err = QuestService.turnInQuest(player, board, slot);
                sendBoardView(player, board, slot, err != null ? err : "Hoàn thành! Đã trao phần thưởng.", err != null);
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(SUBMIT_RIDDLE_C2S, (server, player, handler, buf, responseSender) -> {
            BlockPos pos = buf.readBlockPos();
            int slot = buf.readInt();
            String answer = buf.readString(128);
            server.execute(() -> {
                NoticeBoardBlockEntity board = getValidBoard(player, pos);
                if (board == null) return;
                String res = QuestService.submitRiddle(player, board, slot, answer);
                boolean isErr = res.startsWith("ERR:");
                String msg = res.contains(":") ? res.substring(res.indexOf(':') + 1) : res;
                sendBoardView(player, board, slot, msg, isErr);
            });
        });
    }

    private static NoticeBoardBlockEntity getValidBoard(ServerPlayerEntity player, BlockPos pos) {
        if (player.getWorld() == null) return null;
        if (player.squaredDistanceTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 100.0) {
            return null;
        }
        BlockEntity be = player.getWorld().getBlockEntity(pos);
        return (be instanceof NoticeBoardBlockEntity board) ? board : null;
    }
}
