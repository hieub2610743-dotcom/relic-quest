package com.questboard.quest;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtInt;
import net.minecraft.nbt.NbtList;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PlayerQuestEntry {
    public UUID instanceId;
    public String questId;
    public String title;
    public QuestCategory category;
    public QuestRank rank;

    public List<Integer> slayProgress = new ArrayList<>();
    public boolean riddleSolved = false;
    public int quizStep = 0;
    public int attemptsUsed = 0;
    public boolean biomeReached = false;

    public String cipherWord = "";
    public String plainWord = "";
    public int shift = 0;

    public PlayerQuestEntry() {
        this.instanceId = UUID.randomUUID();
        this.questId = "";
        this.title = "";
        this.category = QuestCategory.SLAY;
        this.rank = QuestRank.D;
    }

    public static PlayerQuestEntry create(QuestInstance inst, QuestDefinition def) {
        PlayerQuestEntry e = new PlayerQuestEntry();
        e.instanceId = inst.instanceId;
        e.questId = def.id;
        e.title = def.title;
        e.category = def.getCategoryEnum();
        e.rank = def.getRankEnum();
        if (def.slayTargets != null) {
            for (int i = 0; i < def.slayTargets.size(); i++) {
                e.slayProgress.add(0);
            }
        }
        e.cipherWord = inst.dynamicCipherWord;
        e.plainWord = inst.dynamicPlainWord;
        e.shift = inst.dynamicShift;
        return e;
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.putUuid("instanceId", instanceId);
        nbt.putString("questId", questId);
        nbt.putString("title", title);
        nbt.putString("category", category.name());
        nbt.putString("rank", rank.name());
        NbtList list = new NbtList();
        for (int p : slayProgress) {
            list.add(NbtInt.of(p));
        }
        nbt.put("slayProgress", list);
        nbt.putBoolean("riddleSolved", riddleSolved);
        nbt.putInt("quizStep", quizStep);
        nbt.putInt("attemptsUsed", attemptsUsed);
        nbt.putBoolean("biomeReached", biomeReached);
        nbt.putString("cipher", cipherWord);
        nbt.putString("plain", plainWord);
        nbt.putInt("shift", shift);
        return nbt;
    }

    public static PlayerQuestEntry fromNbt(NbtCompound nbt) {
        PlayerQuestEntry e = new PlayerQuestEntry();
        if (nbt.containsUuid("instanceId")) e.instanceId = nbt.getUuid("instanceId");
        e.questId = nbt.getString("questId");
        e.title = nbt.getString("title");
        e.category = QuestCategory.fromString(nbt.getString("category"));
        e.rank = QuestRank.fromString(nbt.getString("rank"));
        NbtList list = nbt.getList("slayProgress", NbtElement.INT_TYPE);
        for (int i = 0; i < list.size(); i++) {
            e.slayProgress.add(list.getInt(i));
        }
        e.riddleSolved = nbt.getBoolean("riddleSolved");
        e.quizStep = nbt.getInt("quizStep");
        e.attemptsUsed = nbt.getInt("attemptsUsed");
        e.biomeReached = nbt.getBoolean("biomeReached");
        e.cipherWord = nbt.getString("cipher");
        e.plainWord = nbt.getString("plain");
        e.shift = nbt.getInt("shift");
        return e;
    }
}
