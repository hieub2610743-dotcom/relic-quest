package com.questboard.quest;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentLevelEntry;
import net.minecraft.item.EnchantedBookItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.StringNbtReader;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public class QuestDefinition {
    public String id = "";
    public String category = "SLAY";
    public String rank = "D";
    public String title = "";
    public String lore = "";
    public String objectiveText = "";

    public List<SlayTarget> slayTargets = new ArrayList<>();
    public List<ItemRequirement> gatherTargets = new ArrayList<>();
    public RiddleData riddle = null;

    public List<RewardItem> rewards = new ArrayList<>();
    public int xp = 50;

    public QuestCategory getCategoryEnum() {
        return QuestCategory.fromString(category);
    }

    public QuestRank getRankEnum() {
        return QuestRank.fromString(rank);
    }

    public static class SlayTarget {
        public List<String> entities = new ArrayList<>();
        public int count = 1;
        public String label = "";
        public String dimension = "";
    }

    public static class ItemRequirement {
        public String item = "minecraft:emerald";
        public int count = 1;
        public String label = "";

        public Item resolveItem() {
            Identifier id = Identifier.tryParse(item);
            if (id == null) return Items.AIR;
            return Registries.ITEM.getOrEmpty(id).orElse(Items.AIR);
        }
    }

    public static class RewardItem {
        public String item = "minecraft:emerald";
        public int count = 1;
        public String nbt = "";
        public String enchant = "";
        public int level = 1;

        public ItemStack toItemStack() {
            Identifier id = Identifier.tryParse(item);
            Item it = id != null ? Registries.ITEM.getOrEmpty(id).orElse(Items.EMERALD) : Items.EMERALD;
            ItemStack stack = new ItemStack(it, Math.max(1, count));

            if (nbt != null && !nbt.isEmpty()) {
                try {
                    NbtCompound tag = StringNbtReader.parse(nbt);
                    stack.setNbt(tag);
                } catch (Exception ignored) {
                }
            }

            if (enchant != null && !enchant.isEmpty()) {
                Identifier enchId = Identifier.tryParse(enchant);
                if (enchId != null) {
                    Enchantment e = Registries.ENCHANTMENT.getOrEmpty(enchId).orElse(null);
                    if (e != null) {
                        if (it == Items.ENCHANTED_BOOK) {
                            EnchantedBookItem.addEnchantment(stack, new EnchantmentLevelEntry(e, Math.max(1, level)));
                        } else {
                            stack.addEnchantment(e, Math.max(1, level));
                        }
                    }
                }
            }
            return stack;
        }
    }

    public static class RiddleData {
        // MULTIPLE_CHOICE | PASSCODE | DYNAMIC_CAESAR | ITEM_RIDDLE | BIOME_CHECK | MULTI_QUIZ
        public String type = "MULTIPLE_CHOICE";
        public String prompt = "";
        public List<String> choices = new ArrayList<>();
        public int answerIndex = 0;
        public String answer = "";
        public int maxAttempts = 3;

        public List<String> wordPool = new ArrayList<>();
        public int minShift = 1;
        public int maxShift = 5;

        public List<ItemRequirement> requiredItems = new ArrayList<>();

        public List<String> targetBiomes = new ArrayList<>();
        public String biomeHint = "";

        public int maxMistakes = 1;
        public List<QuizQuestion> questions = new ArrayList<>();
    }

    public static class QuizQuestion {
        public String prompt = "";
        public List<String> choices = new ArrayList<>();
        public int answerIndex = 0;
    }
}
