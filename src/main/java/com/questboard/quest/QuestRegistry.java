package com.questboard.quest;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.questboard.NoticeBoardQuestsMod;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class QuestRegistry {
    private static final Gson GSON = new Gson();
    private static final Map<String, QuestDefinition> BY_ID = new LinkedHashMap<>();
    private static final String[] BUILTIN_FILES = {
            "/data/noticeboardquests/quests/d_rank.json",
            "/data/noticeboardquests/quests/c_rank.json",
            "/data/noticeboardquests/quests/b_rank.json",
            "/data/noticeboardquests/quests/a_rank.json",
            "/data/noticeboardquests/quests/s_rank.json",
            "/data/noticeboardquests/quests/relic.json"
    };

    private static final float[] SLOT_TILTS = { 1.8f, -1.1f, 1.5f };

    public static void loadBuiltin() {
        BY_ID.clear();
        for (String path : BUILTIN_FILES) {
            try (InputStream is = QuestRegistry.class.getResourceAsStream(path)) {
                if (is == null) continue;
                try (Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                    parseQuestJson(reader);
                }
            } catch (Exception e) {
                NoticeBoardQuestsMod.LOGGER.error("Failed loading builtin quest file: {}", path, e);
            }
        }
        NoticeBoardQuestsMod.LOGGER.info("Loaded {} builtin quests", BY_ID.size());
    }

    public static void loadFromResourceManager(ResourceManager manager) {
        Map<Identifier, Resource> resources = manager.findResources("quests",
                id -> id.getNamespace().equals(NoticeBoardQuestsMod.MOD_ID) && id.getPath().endsWith(".json"));
        if (resources.isEmpty()) {
            loadBuiltin();
            return;
        }
        BY_ID.clear();
        List<Map.Entry<Identifier, Resource>> entries = new ArrayList<>(resources.entrySet());
        entries.sort(Comparator.comparing(e -> e.getKey().toString()));
        for (Map.Entry<Identifier, Resource> entry : entries) {
            try (InputStream is = entry.getValue().getInputStream();
                 Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                parseQuestJson(reader);
            } catch (Exception e) {
                NoticeBoardQuestsMod.LOGGER.error("Failed loading datapack quest file: {}", entry.getKey(), e);
            }
        }
        if (BY_ID.isEmpty()) {
            loadBuiltin();
        }
        NoticeBoardQuestsMod.LOGGER.info("Loaded {} total quests from resource manager", BY_ID.size());
    }

    private static void parseQuestJson(Reader reader) {
        JsonObject root = GSON.fromJson(reader, JsonObject.class);
        if (root == null || !root.has("quests")) return;
        JsonArray arr = root.getAsJsonArray("quests");
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            QuestDefinition def = GSON.fromJson(el, QuestDefinition.class);
            if (def != null && def.id != null && !def.id.isEmpty()) {
                BY_ID.put(def.id, def);
            }
        }
    }

    public static QuestDefinition getById(String id) {
        return BY_ID.get(id);
    }

    public static Collection<QuestDefinition> getAll() {
        return Collections.unmodifiableCollection(BY_ID.values());
    }

    public static List<QuestInstance> rollBoardQuests(Random rng) {
        if (BY_ID.isEmpty()) loadBuiltin();
        QuestConfig cfg = QuestConfig.get();

        int minQ = Math.max(1, Math.min(3, cfg.minQuests));
        int maxQ = Math.max(minQ, Math.min(3, cfg.maxQuests));
        int count = minQ + rng.nextInt(maxQ - minQ + 1);

        List<QuestInstance> result = new ArrayList<>();
        Set<String> usedQuestIds = new HashSet<>();
        Set<QuestCategory> usedCategories = new HashSet<>();

        for (int slot = 0; slot < count; slot++) {
            QuestCategory cat = pickWeightedCategory(rng, cfg, cfg.allowDuplicateCategory ? null : usedCategories);
            QuestRank rank = pickWeightedRank(rng, cfg, cat);

            QuestDefinition chosen = pickQuest(rng, cat, rank, usedQuestIds);
            if (chosen == null) {
                chosen = pickAnyQuest(rng, cfg, usedQuestIds);
            }
            if (chosen == null) break;

            usedQuestIds.add(chosen.id);
            usedCategories.add(chosen.getCategoryEnum());
            float tilt = SLOT_TILTS[slot % SLOT_TILTS.length] + (rng.nextFloat() - 0.5f) * 1.4f;
            result.add(QuestInstance.createFrom(chosen, rng, tilt));
        }
        return result;
    }

    private static QuestCategory pickWeightedCategory(Random rng, QuestConfig cfg, Set<QuestCategory> exclude) {
        List<QuestCategory> pool = new ArrayList<>();
        int totalWeight = 0;
        for (QuestCategory c : QuestCategory.values()) {
            if (exclude != null && exclude.contains(c)) continue;
            int w = cfg.getCategoryWeight(c);
            if (w <= 0) continue;
            if (!hasAnyQuestInCategory(c)) continue;
            pool.add(c);
            totalWeight += w;
        }
        if (pool.isEmpty() || totalWeight <= 0) return QuestCategory.SLAY;
        int roll = rng.nextInt(totalWeight);
        int acc = 0;
        for (QuestCategory c : pool) {
            acc += cfg.getCategoryWeight(c);
            if (roll < acc) return c;
        }
        return pool.get(0);
    }

    private static QuestRank pickWeightedRank(Random rng, QuestConfig cfg, QuestCategory cat) {
        List<QuestRank> pool = new ArrayList<>();
        int totalWeight = 0;
        for (QuestRank r : QuestRank.values()) {
            int w = cfg.getRankWeight(r);
            if (w <= 0) continue;
            if (!hasQuest(cat, r)) continue;
            pool.add(r);
            totalWeight += w;
        }
        if (pool.isEmpty() || totalWeight <= 0) return QuestRank.D;
        int roll = rng.nextInt(totalWeight);
        int acc = 0;
        for (QuestRank r : pool) {
            acc += cfg.getRankWeight(r);
            if (roll < acc) return r;
        }
        return pool.get(0);
    }

    private static boolean hasAnyQuestInCategory(QuestCategory c) {
        for (QuestDefinition d : BY_ID.values()) {
            if (d.getCategoryEnum() == c) return true;
        }
        return false;
    }

    private static boolean hasQuest(QuestCategory c, QuestRank r) {
        for (QuestDefinition d : BY_ID.values()) {
            if (d.getCategoryEnum() == c && d.getRankEnum() == r) return true;
        }
        return false;
    }

    private static QuestDefinition pickQuest(Random rng, QuestCategory cat, QuestRank rank, Set<String> usedIds) {
        List<QuestDefinition> candidates = new ArrayList<>();
        for (QuestDefinition d : BY_ID.values()) {
            if (d.getCategoryEnum() == cat && d.getRankEnum() == rank && !usedIds.contains(d.id)) {
                candidates.add(d);
            }
        }
        if (candidates.isEmpty()) {
            for (QuestDefinition d : BY_ID.values()) {
                if (d.getCategoryEnum() == cat && d.getRankEnum() == rank) {
                    candidates.add(d);
                }
            }
        }
        if (candidates.isEmpty()) return null;
        return candidates.get(rng.nextInt(candidates.size()));
    }

    private static QuestDefinition pickAnyQuest(Random rng, QuestConfig cfg, Set<String> usedIds) {
        List<QuestDefinition> candidates = new ArrayList<>();
        for (QuestDefinition d : BY_ID.values()) {
            if (cfg.getCategoryWeight(d.getCategoryEnum()) > 0 && cfg.getRankWeight(d.getRankEnum()) > 0 && !usedIds.contains(d.id)) {
                candidates.add(d);
            }
        }
        if (candidates.isEmpty()) {
            candidates.addAll(BY_ID.values());
        }
        return candidates.isEmpty() ? null : candidates.get(rng.nextInt(candidates.size()));
    }
}
