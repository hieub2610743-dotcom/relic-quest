package com.questboard.quest;

import net.minecraft.nbt.NbtCompound;

import java.util.Random;
import java.util.UUID;

public class QuestInstance {
    public UUID instanceId;
    public String questId;
    public QuestCategory category;
    public QuestRank rank;
    public String dynamicCipherWord = "";
    public String dynamicPlainWord = "";
    public int dynamicShift = 0;
    public float tiltDegrees = 0.0f;
    public int coinReward = 0;   // Xu đồng (D, C, B)
    public int silverReward = 0; // Xu bạc (A)
    public int goldReward = 0;   // Xu vàng (A)

    public QuestInstance() {
        this.instanceId = UUID.randomUUID();
        this.questId = "";
        this.category = QuestCategory.SLAY;
        this.rank = QuestRank.D;
    }

    public static QuestInstance createFrom(QuestDefinition def, Random rng, float tilt) {
        QuestInstance inst = new QuestInstance();
        inst.instanceId = UUID.randomUUID();
        inst.questId = def.id;
        inst.category = def.getCategoryEnum();
        inst.rank = def.getRankEnum();
        inst.tiltDegrees = tilt;
        inst.rollRewards(rng);

        if (def.riddle != null && "DYNAMIC_CAESAR".equalsIgnoreCase(def.riddle.type)) {
            String plain = (def.riddle.wordPool != null && !def.riddle.wordPool.isEmpty())
                    ? def.riddle.wordPool.get(rng.nextInt(def.riddle.wordPool.size())).toUpperCase()
                    : "IRON";
            int minS = Math.max(1, def.riddle.minShift);
            int maxS = Math.max(minS, def.riddle.maxShift);
            int shift = minS + rng.nextInt(maxS - minS + 1);
            inst.dynamicPlainWord = plain;
            inst.dynamicShift = shift;
            inst.dynamicCipherWord = applyCaesar(plain, shift);
        }
        return inst;
    }

    public void rollRewards(Random rng) {
        this.coinReward = 0;
        this.silverReward = 0;
        this.goldReward = 0;
        switch (this.rank) {
            case D -> this.coinReward = 5 + rng.nextInt(5);  // 5..9 xu đồng
            case C -> this.coinReward = 9 + rng.nextInt(5);  // 9..13 xu đồng
            case B -> this.coinReward = 13 + rng.nextInt(5); // 13..17 xu đồng
            case A -> {
                this.goldReward = 1;
                this.silverReward = rng.nextInt(6);          // 0..5 xu bạc (1 vàng -> 1 vàng + 5 bạc)
            }
            default -> {
            }
        }
    }

    public boolean hasCoinReward() {
        return coinReward > 0 || silverReward > 0 || goldReward > 0;
    }

    public static int rollCopperReward(QuestRank rank, Random rng) {
        return switch (rank) {
            case D -> 5 + rng.nextInt(5);  // 5..9
            case C -> 9 + rng.nextInt(5);  // 9..13
            case B -> 13 + rng.nextInt(5); // 13..17
            default -> 0;
        };
    }

    public static String applyCaesar(String word, int shift) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            char c = Character.toUpperCase(word.charAt(i));
            if (c >= 'A' && c <= 'Z') {
                sb.append((char) ('A' + (c - 'A' + shift + 26) % 26));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public NbtCompound toNbt() {
        NbtCompound nbt = new NbtCompound();
        nbt.putUuid("instanceId", instanceId);
        nbt.putString("questId", questId);
        nbt.putString("category", category.name());
        nbt.putString("rank", rank.name());
        nbt.putString("cipher", dynamicCipherWord);
        nbt.putString("plain", dynamicPlainWord);
        nbt.putInt("shift", dynamicShift);
        nbt.putFloat("tilt", tiltDegrees);
        nbt.putInt("coinReward", coinReward);
        nbt.putInt("silverReward", silverReward);
        nbt.putInt("goldReward", goldReward);
        return nbt;
    }

    public static QuestInstance fromNbt(NbtCompound nbt) {
        QuestInstance inst = new QuestInstance();
        inst.instanceId = nbt.containsUuid("instanceId") ? nbt.getUuid("instanceId") : UUID.randomUUID();
        inst.questId = nbt.getString("questId");
        inst.category = QuestCategory.fromString(nbt.getString("category"));
        inst.rank = QuestRank.fromString(nbt.getString("rank"));
        inst.dynamicCipherWord = nbt.getString("cipher");
        inst.dynamicPlainWord = nbt.getString("plain");
        inst.dynamicShift = nbt.getInt("shift");
        inst.tiltDegrees = nbt.getFloat("tilt");
        inst.coinReward = nbt.getInt("coinReward");
        inst.silverReward = nbt.getInt("silverReward");
        inst.goldReward = nbt.getInt("goldReward");
        return inst;
    }
}
