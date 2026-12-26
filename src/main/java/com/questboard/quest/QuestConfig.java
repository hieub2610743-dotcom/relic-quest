package com.questboard.quest;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.questboard.NoticeBoardQuestsMod;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public class QuestConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static QuestConfig instance = new QuestConfig();

    public int resetHours = 24;
    public int minQuests = 1;
    public int maxQuests = 3;
    public boolean allowDuplicateCategory = true;

    public Map<String, Integer> categoryWeights = defaultCategoryWeights();
    public Map<String, Integer> rankWeights = defaultRankWeights();

    private static Map<String, Integer> defaultCategoryWeights() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("SLAY", 35);
        m.put("GATHER", 35);
        m.put("RIDDLE", 30);
        m.put("RELIC", 4);
        return m;
    }

    private static Map<String, Integer> defaultRankWeights() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("D", 40);
        m.put("C", 33);
        m.put("B", 17);
        m.put("A", 10);
        m.put("S", 0);
        return m;
    }

    public static QuestConfig get() {
        return instance;
    }

    public long getResetDurationMs() {
        return Math.max(1L, resetHours) * 3_600_000L;
    }

    public int getCategoryWeight(QuestCategory category) {
        if (categoryWeights == null) return 0;
        return Math.max(0, categoryWeights.getOrDefault(category.name(), 0));
    }

    public int getRankWeight(QuestRank rank) {
        if (rankWeights == null) return 0;
        return Math.max(0, rankWeights.getOrDefault(rank.name(), 0));
    }

    public static void load() {
        Path configPath = FabricLoader.getInstance().getConfigDir().resolve("noticeboardquests.json");
        try {
            if (Files.exists(configPath)) {
                try (Reader reader = Files.newBufferedReader(configPath, StandardCharsets.UTF_8)) {
                    QuestConfig loaded = GSON.fromJson(reader, QuestConfig.class);
                    if (loaded != null) {
                        if (loaded.categoryWeights == null || loaded.categoryWeights.isEmpty()) {
                            loaded.categoryWeights = defaultCategoryWeights();
                        }
                        if (loaded.rankWeights == null || loaded.rankWeights.isEmpty()) {
                            loaded.rankWeights = defaultRankWeights();
                        }
                        loaded.minQuests = Math.max(1, Math.min(3, loaded.minQuests));
                        loaded.maxQuests = Math.max(loaded.minQuests, Math.min(3, loaded.maxQuests));
                        instance = loaded;
                        NoticeBoardQuestsMod.LOGGER.info("Loaded noticeboardquests.json config");
                        return;
                    }
                }
            }
            instance = new QuestConfig();
            Files.createDirectories(configPath.getParent());
            try (Writer writer = Files.newBufferedWriter(configPath, StandardCharsets.UTF_8)) {
                GSON.toJson(instance, writer);
            }
            NoticeBoardQuestsMod.LOGGER.info("Created default noticeboardquests.json config");
        } catch (IOException e) {
            NoticeBoardQuestsMod.LOGGER.error("Failed to load/create noticeboardquests config", e);
            instance = new QuestConfig();
        }
    }
}
