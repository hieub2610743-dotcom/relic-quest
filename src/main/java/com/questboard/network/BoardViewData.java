package com.questboard.network;

import com.questboard.quest.QuestCategory;
import com.questboard.quest.QuestRank;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class BoardViewData {
    public BlockPos boardPos = BlockPos.ORIGIN;
    public long nextResetEpochMs = 0L;
    public long serverNowEpochMs = 0L;
    public int initialSlot = -1;
    public String feedbackMessage = "";
    public boolean feedbackError = false;
    public List<SlotView> slots = new ArrayList<>();

    public enum Status {
        AVAILABLE, ACTIVE, READY, COMPLETED
    }

    public static class ProgressLine {
        public String label = "";
        public int current = 0;
        public int target = 1;
        public boolean hideName = false;

        public ProgressLine() {}

        public ProgressLine(String label, int current, int target, boolean hideName) {
            this.label = label;
            this.current = current;
            this.target = target;
            this.hideName = hideName;
        }
    }

    public static class SlotView {
        public int slotIndex = 0;
        public UUID instanceId = UUID.randomUUID();
        public String questId = "";
        public QuestCategory category = QuestCategory.SLAY;
        public QuestRank rank = QuestRank.D;
        public String title = "";
        public String lore = "";
        public String objectiveText = "";
        public Status status = Status.AVAILABLE;
        public List<ProgressLine> progressLines = new ArrayList<>();
        public List<ItemStack> rewardStacks = new ArrayList<>();
        public int xpReward = 0;
        public int coinReward = 0;
        public int silverReward = 0;
        public int goldReward = 0;

        public String riddleType = "";
        public String riddlePrompt = "";
        public List<String> riddleChoices = new ArrayList<>();
        public int quizStep = 0;
        public int quizTotal = 0;
        public int attemptsUsed = 0;
        public int maxAttempts = 0;
        public boolean riddleSolved = false;
        public boolean biomeReached = false;
        public String biomeHint = "";
    }

    public void write(PacketByteBuf buf) {
        buf.writeBlockPos(boardPos);
        buf.writeLong(nextResetEpochMs);
        buf.writeLong(serverNowEpochMs);
        buf.writeInt(initialSlot);
        buf.writeString(feedbackMessage == null ? "" : feedbackMessage);
        buf.writeBoolean(feedbackError);

        buf.writeVarInt(slots.size());
        for (SlotView s : slots) {
            buf.writeInt(s.slotIndex);
            buf.writeUuid(s.instanceId);
            buf.writeString(s.questId);
            buf.writeString(s.category.name());
            buf.writeString(s.rank.name());
            buf.writeString(s.title);
            buf.writeString(s.lore);
            buf.writeString(s.objectiveText);
            buf.writeEnumConstant(s.status);

            buf.writeVarInt(s.progressLines.size());
            for (ProgressLine pl : s.progressLines) {
                buf.writeString(pl.label);
                buf.writeInt(pl.current);
                buf.writeInt(pl.target);
                buf.writeBoolean(pl.hideName);
            }

            buf.writeVarInt(s.rewardStacks.size());
            for (ItemStack st : s.rewardStacks) {
                buf.writeItemStack(st);
            }
            buf.writeInt(s.xpReward);
            buf.writeInt(s.coinReward);
            buf.writeInt(s.silverReward);
            buf.writeInt(s.goldReward);

            buf.writeString(s.riddleType);
            buf.writeString(s.riddlePrompt);
            buf.writeVarInt(s.riddleChoices.size());
            for (String ch : s.riddleChoices) {
                buf.writeString(ch);
            }
            buf.writeInt(s.quizStep);
            buf.writeInt(s.quizTotal);
            buf.writeInt(s.attemptsUsed);
            buf.writeInt(s.maxAttempts);
            buf.writeBoolean(s.riddleSolved);
            buf.writeBoolean(s.biomeReached);
            buf.writeString(s.biomeHint);
        }
    }

    public static BoardViewData read(PacketByteBuf buf) {
        BoardViewData data = new BoardViewData();
        data.boardPos = buf.readBlockPos();
        data.nextResetEpochMs = buf.readLong();
        data.serverNowEpochMs = buf.readLong();
        data.initialSlot = buf.readInt();
        data.feedbackMessage = buf.readString();
        data.feedbackError = buf.readBoolean();

        int count = buf.readVarInt();
        for (int i = 0; i < count; i++) {
            SlotView s = new SlotView();
            s.slotIndex = buf.readInt();
            s.instanceId = buf.readUuid();
            s.questId = buf.readString();
            s.category = QuestCategory.fromString(buf.readString());
            s.rank = QuestRank.fromString(buf.readString());
            s.title = buf.readString();
            s.lore = buf.readString();
            s.objectiveText = buf.readString();
            s.status = buf.readEnumConstant(Status.class);

            int pCount = buf.readVarInt();
            for (int j = 0; j < pCount; j++) {
                s.progressLines.add(new ProgressLine(buf.readString(), buf.readInt(), buf.readInt(), buf.readBoolean()));
            }

            int rCount = buf.readVarInt();
            for (int j = 0; j < rCount; j++) {
                s.rewardStacks.add(buf.readItemStack());
            }
            s.xpReward = buf.readInt();
            s.coinReward = buf.readInt();
            s.silverReward = buf.readInt();
            s.goldReward = buf.readInt();

            s.riddleType = buf.readString();
            s.riddlePrompt = buf.readString();
            int cCount = buf.readVarInt();
            for (int j = 0; j < cCount; j++) {
                s.riddleChoices.add(buf.readString());
            }
            s.quizStep = buf.readInt();
            s.quizTotal = buf.readInt();
            s.attemptsUsed = buf.readInt();
            s.maxAttempts = buf.readInt();
            s.riddleSolved = buf.readBoolean();
            s.biomeReached = buf.readBoolean();
            s.biomeHint = buf.readString();

            data.slots.add(s);
        }
        return data;
    }
}
