package com.questboard.quest;

import com.questboard.block.NoticeBoardBlockEntity;
import com.questboard.network.BoardViewData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.world.biome.Biome;

import java.util.List;
import java.util.Optional;
import java.util.Random;

public class QuestService {
    public static final Identifier COPPER_COIN_ID = new Identifier("smp_currency", "copper_coin");
    public static final Identifier SILVER_COIN_ID = new Identifier("smp_currency", "silver_coin");
    public static final Identifier GOLD_COIN_ID = new Identifier("smp_currency", "gold_coin");

    // true = thu hồi di vật khi trả nhiệm vụ; đổi false nếu muốn giữ lại trong túi
    private static final boolean CONSUME_RELIC_ON_TURN_IN = true;

    public static int ensureCoinReward(NoticeBoardBlockEntity board, QuestInstance inst) {
        if (inst.hasCoinReward()) return inst.coinReward;
        inst.rollRewards(new Random());
        if (inst.hasCoinReward()) {
            board.markDirty();
        }
        return inst.coinReward;
    }

    private static Optional<Item> resolveCoin(Identifier id) {
        return Registries.ITEM.getOrEmpty(id)
                .filter(item -> item != Items.AIR);
    }

    private static void giveOrDrop(ServerPlayerEntity player, ItemStack stack) {
        if (!player.getInventory().insertStack(stack)) {
            player.dropItem(stack, false);
        }
    }

    public static BoardViewData buildBoardView(ServerPlayerEntity player, NoticeBoardBlockEntity board,
                                               int initialSlot, String feedback, boolean feedbackError) {
        board.checkResetIfNeeded();
        PlayerQuestState state = PlayerQuestState.get(player.getServer());
        BoardViewData dto = new BoardViewData();
        dto.boardPos = board.getPos();
        dto.nextResetEpochMs = board.getNextResetEpochMs();
        dto.serverNowEpochMs = System.currentTimeMillis();
        dto.initialSlot = initialSlot;
        dto.feedbackMessage = feedback == null ? "" : feedback;
        dto.feedbackError = feedbackError;

        List<QuestInstance> quests = board.getQuests();
        for (int i = 0; i < quests.size(); i++) {
            QuestInstance inst = quests.get(i);
            QuestDefinition def = QuestRegistry.getById(inst.questId);
            if (def == null) continue;

            BoardViewData.SlotView sv = new BoardViewData.SlotView();
            sv.slotIndex = i;
            sv.instanceId = inst.instanceId;
            sv.questId = inst.questId;
            sv.category = inst.category;
            sv.rank = inst.rank;
            sv.title = def.title;
            sv.lore = def.lore;
            sv.objectiveText = def.objectiveText;
            sv.xpReward = def.xp;

            ensureCoinReward(board, inst);
            sv.goldReward = inst.goldReward;
            sv.silverReward = inst.silverReward;
            sv.coinReward = inst.coinReward;
            if (sv.goldReward > 0) {
                resolveCoin(GOLD_COIN_ID).ifPresent(coin -> sv.rewardStacks.add(new ItemStack(coin, sv.goldReward)));
            }
            if (sv.silverReward > 0) {
                resolveCoin(SILVER_COIN_ID).ifPresent(coin -> sv.rewardStacks.add(new ItemStack(coin, sv.silverReward)));
            }
            if (sv.coinReward > 0) {
                resolveCoin(COPPER_COIN_ID).ifPresent(coin -> sv.rewardStacks.add(new ItemStack(coin, sv.coinReward)));
            }

            PlayerQuestEntry entry = state.getActiveEntry(player.getUuid(), inst.instanceId);
            boolean completed = state.isCompleted(player.getUuid(), inst.instanceId);

            if (completed) {
                sv.status = BoardViewData.Status.COMPLETED;
            } else if (entry == null) {
                sv.status = BoardViewData.Status.AVAILABLE;
            } else if (isReadyToTurnIn(player, entry, def)) {
                sv.status = BoardViewData.Status.READY;
            } else {
                sv.status = BoardViewData.Status.ACTIVE;
            }

            fillProgressLines(sv, player, entry, def);
            fillRiddleView(sv, inst, entry, def);
            dto.slots.add(sv);
        }
        return dto;
    }

    private static void fillProgressLines(BoardViewData.SlotView sv, ServerPlayerEntity player,
                                          PlayerQuestEntry entry, QuestDefinition def) {
        QuestCategory cat = def.getCategoryEnum();
        if (cat == QuestCategory.SLAY && def.slayTargets != null) {
            for (int i = 0; i < def.slayTargets.size(); i++) {
                QuestDefinition.SlayTarget t = def.slayTargets.get(i);
                int cur = (entry != null && i < entry.slayProgress.size()) ? entry.slayProgress.get(i) : 0;
                if (sv.status == BoardViewData.Status.COMPLETED) cur = t.count;
                sv.progressLines.add(new BoardViewData.ProgressLine(t.label, Math.min(cur, t.count), t.count, false));
            }
        } else if ((cat == QuestCategory.GATHER || cat == QuestCategory.RELIC) && def.gatherTargets != null) {
            for (QuestDefinition.ItemRequirement req : def.gatherTargets) {
                int has = countPlayerItem(player, req.resolveItem());
                if (sv.status == BoardViewData.Status.COMPLETED) has = req.count;
                sv.progressLines.add(new BoardViewData.ProgressLine(req.label, Math.min(has, req.count), req.count, false));
            }
        } else if (def.riddle != null && "ITEM_RIDDLE".equalsIgnoreCase(def.riddle.type) && def.riddle.requiredItems != null) {
            for (QuestDefinition.ItemRequirement req : def.riddle.requiredItems) {
                int has = countPlayerItem(player, req.resolveItem());
                if (sv.status == BoardViewData.Status.COMPLETED) has = req.count;
                sv.progressLines.add(new BoardViewData.ProgressLine(req.label, Math.min(has, req.count), req.count, true));
            }
        } else if (def.riddle != null && "BIOME_CHECK".equalsIgnoreCase(def.riddle.type)) {
            int done = (sv.status == BoardViewData.Status.COMPLETED || (entry != null && entry.biomeReached)) ? 1 : 0;
            sv.progressLines.add(new BoardViewData.ProgressLine("Khám phá vùng manh mối", done, 1, false));
        } else if (def.riddle != null && "MULTI_QUIZ".equalsIgnoreCase(def.riddle.type)) {
            int total = def.riddle.questions != null ? def.riddle.questions.size() : 3;
            int done = (sv.status == BoardViewData.Status.COMPLETED || (entry != null && entry.riddleSolved)) ? total : (entry != null ? entry.quizStep : 0);
            sv.progressLines.add(new BoardViewData.ProgressLine("Chuỗi câu hỏi", done, total, false));
        } else if (def.riddle != null) {
            int done = (sv.status == BoardViewData.Status.COMPLETED || (entry != null && entry.riddleSolved)) ? 1 : 0;
            sv.progressLines.add(new BoardViewData.ProgressLine("Giải mã câu đố", done, 1, false));
        }
    }

    private static void fillRiddleView(BoardViewData.SlotView sv, QuestInstance inst,
                                       PlayerQuestEntry entry, QuestDefinition def) {
        if (def.riddle == null) return;
        QuestDefinition.RiddleData r = def.riddle;
        sv.riddleType = r.type.toUpperCase();
        sv.riddleSolved = entry != null && entry.riddleSolved;
        sv.biomeReached = entry != null && entry.biomeReached;
        sv.attemptsUsed = entry != null ? entry.attemptsUsed : 0;
        sv.biomeHint = r.biomeHint == null ? "" : r.biomeHint;

        if ("DYNAMIC_CAESAR".equalsIgnoreCase(r.type)) {
            String cipher = inst.dynamicCipherWord.isEmpty() ? "KVTQ" : inst.dynamicCipherWord;
            int shift = inst.dynamicShift > 0 ? inst.dynamicShift : 2;
            sv.riddlePrompt = String.format(r.prompt, cipher, shift);
            sv.maxAttempts = r.maxAttempts;
        } else if ("MULTI_QUIZ".equalsIgnoreCase(r.type)) {
            sv.quizTotal = r.questions != null ? r.questions.size() : 0;
            sv.quizStep = entry != null ? entry.quizStep : 0;
            sv.maxAttempts = r.maxMistakes + 1;
            if (r.questions != null && sv.quizStep < r.questions.size() && !sv.riddleSolved) {
                QuestDefinition.QuizQuestion q = r.questions.get(sv.quizStep);
                sv.riddlePrompt = q.prompt;
                sv.riddleChoices.addAll(q.choices);
            } else {
                sv.riddlePrompt = "Bạn đã vượt qua toàn bộ thử thách của Hội Học Giả!";
            }
        } else if ("MULTIPLE_CHOICE".equalsIgnoreCase(r.type)) {
            sv.riddlePrompt = r.prompt;
            sv.riddleChoices.addAll(r.choices);
            sv.maxAttempts = r.maxAttempts;
        } else {
            sv.riddlePrompt = r.prompt;
            sv.maxAttempts = r.maxAttempts;
        }
    }

    public static boolean isReadyToTurnIn(ServerPlayerEntity player, PlayerQuestEntry entry, QuestDefinition def) {
        if (entry == null || def == null) return false;
        QuestCategory cat = def.getCategoryEnum();
        if (cat == QuestCategory.SLAY) {
            if (def.slayTargets == null || def.slayTargets.isEmpty()) return false;
            for (int i = 0; i < def.slayTargets.size(); i++) {
                int cur = i < entry.slayProgress.size() ? entry.slayProgress.get(i) : 0;
                if (cur < def.slayTargets.get(i).count) return false;
            }
            return true;
        }
        if (cat == QuestCategory.GATHER || cat == QuestCategory.RELIC) {
            if (def.gatherTargets == null || def.gatherTargets.isEmpty()) return false;
            for (QuestDefinition.ItemRequirement req : def.gatherTargets) {
                if (countPlayerItem(player, req.resolveItem()) < req.count) return false;
            }
            return true;
        }
        if (cat == QuestCategory.RIDDLE && def.riddle != null) {
            String t = def.riddle.type.toUpperCase();
            if ("ITEM_RIDDLE".equals(t)) {
                if (def.riddle.requiredItems == null) return false;
                for (QuestDefinition.ItemRequirement req : def.riddle.requiredItems) {
                    if (countPlayerItem(player, req.resolveItem()) < req.count) return false;
                }
                return true;
            }
            if ("BIOME_CHECK".equals(t)) {
                return entry.biomeReached || entry.riddleSolved;
            }
            return entry.riddleSolved;
        }
        return false;
    }

    public static int countPlayerItem(ServerPlayerEntity player, Item item) {
        if (item == Items.AIR) return 0;
        int total = 0;
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack st = player.getInventory().getStack(i);
            if (!st.isEmpty() && st.isOf(item)) {
                total += st.getCount();
            }
        }
        return total;
    }

    private static boolean consumePlayerItem(ServerPlayerEntity player, Item item, int amount) {
        if (countPlayerItem(player, item) < amount) return false;
        int left = amount;
        for (int i = 0; i < player.getInventory().size() && left > 0; i++) {
            ItemStack st = player.getInventory().getStack(i);
            if (!st.isEmpty() && st.isOf(item)) {
                int take = Math.min(left, st.getCount());
                st.decrement(take);
                left -= take;
            }
        }
        return true;
    }

    public static String acceptQuest(ServerPlayerEntity player, NoticeBoardBlockEntity board, int slot) {
        board.checkResetIfNeeded();
        List<QuestInstance> quests = board.getQuests();
        if (slot < 0 || slot >= quests.size()) return "Không tìm thấy tờ nhiệm vụ này!";
        QuestInstance inst = quests.get(slot);
        QuestDefinition def = QuestRegistry.getById(inst.questId);
        if (def == null) return "Dữ liệu nhiệm vụ không hợp lệ!";
        PlayerQuestState state = PlayerQuestState.get(player.getServer());
        if (state.isCompleted(player.getUuid(), inst.instanceId)) {
            return "Bạn đã hoàn thành nhiệm vụ này trong đợt rồi.";
        }
        if (state.getActiveEntry(player.getUuid(), inst.instanceId) != null) {
            return "Bạn đang nhận nhiệm vụ này rồi.";
        }
        state.accept(player.getUuid(), inst, def);
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundCategory.PLAYERS, 1.0f, 1.0f);
        player.sendMessage(Text.literal("[Bảng Nhiệm Vụ] ").formatted(Formatting.GOLD)
                .append(Text.literal("Đã nhận: " + def.title).formatted(Formatting.YELLOW)), false);
        return null;
    }

    public static String abandonQuest(ServerPlayerEntity player, NoticeBoardBlockEntity board, int slot) {
        List<QuestInstance> quests = board.getQuests();
        if (slot < 0 || slot >= quests.size()) return "Không tìm thấy nhiệm vụ!";
        QuestInstance inst = quests.get(slot);
        PlayerQuestState state = PlayerQuestState.get(player.getServer());
        if (state.getActiveEntry(player.getUuid(), inst.instanceId) == null) {
            return "Bạn chưa nhận nhiệm vụ này.";
        }
        state.abandon(player.getUuid(), inst.instanceId);
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ITEM_BOOK_PAGE_TURN, SoundCategory.PLAYERS, 1.0f, 0.75f);
        return null;
    }

    public static String turnInQuest(ServerPlayerEntity player, NoticeBoardBlockEntity board, int slot) {
        List<QuestInstance> quests = board.getQuests();
        if (slot < 0 || slot >= quests.size()) return "Không tìm thấy nhiệm vụ!";
        QuestInstance inst = quests.get(slot);
        QuestDefinition def = QuestRegistry.getById(inst.questId);
        if (def == null) return "Dữ liệu nhiệm vụ không hợp lệ!";
        PlayerQuestState state = PlayerQuestState.get(player.getServer());
        PlayerQuestEntry entry = state.getActiveEntry(player.getUuid(), inst.instanceId);
        if (entry == null) return "Hãy nhận nhiệm vụ trước khi trả!";
        if (!isReadyToTurnIn(player, entry, def)) {
            return "Bạn chưa hoàn thành đủ mục tiêu hoặc chưa đủ vật phẩm trong túi!";
        }

        ensureCoinReward(board, inst);
        Optional<Item> goldOpt = resolveCoin(GOLD_COIN_ID);
        Optional<Item> silverOpt = resolveCoin(SILVER_COIN_ID);
        Optional<Item> copperOpt = resolveCoin(COPPER_COIN_ID);
        if (inst.goldReward > 0 && goldOpt.isEmpty()) {
            return "Không tìm thấy item xu vàng (smp_currency:gold_coin)!";
        }
        if (inst.silverReward > 0 && silverOpt.isEmpty()) {
            return "Không tìm thấy item xu bạc (smp_currency:silver_coin)!";
        }
        if (inst.coinReward > 0 && copperOpt.isEmpty()) {
            return "Chưa cài mod smp_currency nên không thể trả thưởng xu đồng!";
        }

        QuestCategory cat = def.getCategoryEnum();
        boolean shouldConsumeTarget = (cat == QuestCategory.GATHER)
                || (cat == QuestCategory.RELIC && CONSUME_RELIC_ON_TURN_IN);
        if (shouldConsumeTarget && def.gatherTargets != null) {
            for (QuestDefinition.ItemRequirement req : def.gatherTargets) {
                if (!consumePlayerItem(player, req.resolveItem(), req.count)) {
                    return "Thiếu vật phẩm: " + req.label;
                }
            }
        } else if (def.riddle != null && "ITEM_RIDDLE".equalsIgnoreCase(def.riddle.type) && def.riddle.requiredItems != null) {
            for (QuestDefinition.ItemRequirement req : def.riddle.requiredItems) {
                if (!consumePlayerItem(player, req.resolveItem(), req.count)) {
                    return "Bạn chưa mang đủ vật phẩm bí ẩn theo gợi ý!";
                }
            }
        }

        if (inst.goldReward > 0) {
            giveOrDrop(player, new ItemStack(goldOpt.get(), inst.goldReward));
        }
        if (inst.silverReward > 0) {
            giveOrDrop(player, new ItemStack(silverOpt.get(), inst.silverReward));
        }
        if (inst.coinReward > 0) {
            giveOrDrop(player, new ItemStack(copperOpt.get(), inst.coinReward));
        }
        if (def.xp > 0) {
            player.addExperience(def.xp);
        }

        state.markCompleted(player.getUuid(), inst.instanceId);
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.9f, 1.05f);
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_BELL_USE, SoundCategory.BLOCKS, 0.6f, 1.2f);

        StringBuilder rewardSummary = new StringBuilder();
        if (inst.goldReward > 0) {
            rewardSummary.append("+").append(inst.goldReward).append(" Xu Vàng");
        }
        if (inst.silverReward > 0) {
            if (rewardSummary.length() > 0) rewardSummary.append(", ");
            rewardSummary.append("+").append(inst.silverReward).append(" Xu Bạc");
        }
        if (inst.coinReward > 0) {
            if (rewardSummary.length() > 0) rewardSummary.append(", ");
            rewardSummary.append("+").append(inst.coinReward).append(" Xu Đồng");
        }
        if (def.xp > 0) {
            if (rewardSummary.length() > 0) rewardSummary.append(", ");
            rewardSummary.append("+").append(def.xp).append(" XP");
        }
        String rewardSuffix = rewardSummary.length() > 0 ? " (" + rewardSummary + ")" : "";
        player.sendMessage(Text.literal("[Hoàn Thành] ").formatted(Formatting.GREEN)
                .append(Text.literal("[" + def.getRankEnum().getCode() + "] " + def.title + rewardSuffix).formatted(Formatting.GOLD)), false);
        return null;
    }

    public static String submitRiddle(ServerPlayerEntity player, NoticeBoardBlockEntity board, int slot, String rawAnswer) {
        List<QuestInstance> quests = board.getQuests();
        if (slot < 0 || slot >= quests.size()) return "ERR:Không tìm thấy nhiệm vụ!";
        QuestInstance inst = quests.get(slot);
        QuestDefinition def = QuestRegistry.getById(inst.questId);
        if (def == null || def.riddle == null) return "ERR:Nhiệm vụ này không phải giải đố!";
        PlayerQuestState state = PlayerQuestState.get(player.getServer());
        PlayerQuestEntry entry = state.getActiveEntry(player.getUuid(), inst.instanceId);
        if (entry == null) return "ERR:Hãy nhấn 'Nhận Nhiệm Vụ' trước khi giải đố!";
        if (entry.riddleSolved) return "OK:Câu đố đã được giải xong! Hãy nhấn Trả Nhiệm Vụ.";

        QuestDefinition.RiddleData r = def.riddle;
        String type = r.type.toUpperCase();
        String answer = rawAnswer == null ? "" : rawAnswer.trim();

        if ("MULTIPLE_CHOICE".equals(type)) {
            int chosen;
            try {
                chosen = Integer.parseInt(answer);
            } catch (NumberFormatException e) {
                return "ERR:Lựa chọn không hợp lệ.";
            }
            if (chosen == r.answerIndex) {
                entry.riddleSolved = true;
                state.markDirty();
                playSuccessSound(player);
                return "OK:Chính xác! Hãy nhấn 'Trả Nhiệm Vụ' để nhận thưởng.";
            } else {
                entry.attemptsUsed++;
                if (r.maxAttempts > 0 && entry.attemptsUsed >= r.maxAttempts) {
                    state.abandon(player.getUuid(), inst.instanceId);
                    playFailSound(player);
                    return "ERR:Sai quá số lần! Bạn có thể nhận lại nhiệm vụ để thử lại.";
                }
                state.markDirty();
                playFailSound(player);
                return "ERR:Chưa đúng! Còn " + (r.maxAttempts - entry.attemptsUsed) + " lượt thử.";
            }
        }

        if ("PASSCODE".equals(type) || "DYNAMIC_CAESAR".equals(type)) {
            String expected = "DYNAMIC_CAESAR".equals(type) ? inst.dynamicPlainWord : r.answer;
            if (answer.equalsIgnoreCase(expected.trim())) {
                entry.riddleSolved = true;
                state.markDirty();
                playSuccessSound(player);
                return "OK:Mật mã chính xác! Nhấn 'Trả Nhiệm Vụ' để lĩnh thưởng.";
            } else {
                entry.attemptsUsed++;
                if (r.maxAttempts > 0 && entry.attemptsUsed >= r.maxAttempts) {
                    state.abandon(player.getUuid(), inst.instanceId);
                    playFailSound(player);
                    return "ERR:Sai mật mã quá số lần! Bạn có thể nhận lại nhiệm vụ để thử lần nữa.";
                }
                state.markDirty();
                playFailSound(player);
                return "ERR:Sai mật mã! Còn " + (r.maxAttempts - entry.attemptsUsed) + " lượt thử.";
            }
        }

        if ("MULTI_QUIZ".equals(type)) {
            if (r.questions == null || entry.quizStep >= r.questions.size()) {
                entry.riddleSolved = true;
                state.markDirty();
                return "OK:Đã hoàn thành chuỗi câu hỏi!";
            }
            int chosen;
            try {
                chosen = Integer.parseInt(answer);
            } catch (NumberFormatException e) {
                return "ERR:Lựa chọn không hợp lệ.";
            }
            QuestDefinition.QuizQuestion q = r.questions.get(entry.quizStep);
            if (chosen == q.answerIndex) {
                entry.quizStep++;
                if (entry.quizStep >= r.questions.size()) {
                    entry.riddleSolved = true;
                    state.markDirty();
                    playSuccessSound(player);
                    return "OK:Xuất sắc! Đã trả lời đúng cả " + r.questions.size() + " câu. Hãy nhận thưởng!";
                }
                state.markDirty();
                playSuccessSound(player);
                return "OK:Đúng rồi! Mời tiếp tục câu " + (entry.quizStep + 1) + "/" + r.questions.size() + ".";
            } else {
                entry.attemptsUsed++;
                int maxTries = r.maxMistakes + 1;
                if (entry.attemptsUsed >= maxTries) {
                    entry.quizStep = 0;
                    entry.attemptsUsed = 0;
                    state.markDirty();
                    playFailSound(player);
                    return "ERR:Đã sai quá " + r.maxMistakes + " lần! Chuỗi câu hỏi đặt lại từ câu 1.";
                }
                state.markDirty();
                playFailSound(player);
                return "ERR:Chưa đúng! Cẩn thận — chỉ còn " + (maxTries - entry.attemptsUsed) + " cơ hội sai.";
            }
        }

        if ("BIOME_CHECK".equals(type)) {
            if (checkPlayerBiome(player, def)) {
                entry.biomeReached = true;
                entry.riddleSolved = true;
                state.markDirty();
                playSuccessSound(player);
                return "OK:Bạn đang ở đúng vùng manh mối! Nhấn 'Trả Nhiệm Vụ'.";
            }
            playFailSound(player);
            return "ERR:Bạn chưa đến vùng đất trong manh mối (" + (r.biomeHint == null ? "" : r.biomeHint) + ").";
        }

        return "ERR:Hãy mang đúng vật phẩm gợi ý rồi nhấn 'Trả Nhiệm Vụ'.";
    }

    public static void onEntityKilled(ServerWorld world, ServerPlayerEntity player, LivingEntity killed) {
        String entityId = EntityType.getId(killed.getType()).toString();
        String dimId = world.getRegistryKey().getValue().toString();
        PlayerQuestState state = PlayerQuestState.get(world.getServer());
        boolean changed = false;

        for (PlayerQuestEntry entry : state.getActive(player.getUuid()).values()) {
            if (entry.category != QuestCategory.SLAY) continue;
            QuestDefinition def = QuestRegistry.getById(entry.questId);
            if (def == null || def.slayTargets == null) continue;

            for (int i = 0; i < def.slayTargets.size(); i++) {
                QuestDefinition.SlayTarget t = def.slayTargets.get(i);
                while (entry.slayProgress.size() <= i) entry.slayProgress.add(0);
                int cur = entry.slayProgress.get(i);
                if (cur >= t.count) continue;
                if (t.dimension != null && !t.dimension.isEmpty() && !t.dimension.equals(dimId)) continue;
                if (t.entities.contains(entityId)) {
                    cur++;
                    entry.slayProgress.set(i, cur);
                    changed = true;
                    player.sendMessage(Text.literal("[" + def.title + "] ").formatted(Formatting.GOLD)
                            .append(Text.literal(t.label + ": " + cur + "/" + t.count).formatted(cur >= t.count ? Formatting.GREEN : Formatting.WHITE)), true);
                    if (isReadyToTurnIn(player, entry, def)) {
                        player.sendMessage(Text.literal("[" + def.title + "] Đã đủ mục tiêu! Quay lại Bảng Nhiệm Vụ để trả thưởng.").formatted(Formatting.GREEN), false);
                        playSuccessSound(player);
                    }
                }
            }
        }
        if (changed) state.markDirty();
    }

    public static void checkAllPlayersBiomes(MinecraftServer server) {
        PlayerQuestState state = PlayerQuestState.get(server);
        boolean changed = false;
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            for (PlayerQuestEntry entry : state.getActive(player.getUuid()).values()) {
                if (entry.biomeReached || entry.category != QuestCategory.RIDDLE) continue;
                QuestDefinition def = QuestRegistry.getById(entry.questId);
                if (def == null || def.riddle == null || !"BIOME_CHECK".equalsIgnoreCase(def.riddle.type)) continue;
                if (checkPlayerBiome(player, def)) {
                    entry.biomeReached = true;
                    entry.riddleSolved = true;
                    changed = true;
                    playSuccessSound(player);
                    player.sendMessage(Text.literal("[Bảng Nhiệm Vụ] Đã tìm thấy manh mối của \"" + def.title + "\"! Quay lại bảng để nhận thưởng.").formatted(Formatting.GREEN), false);
                }
            }
        }
        if (changed) state.markDirty();
    }

    public static boolean checkPlayerBiome(ServerPlayerEntity player, QuestDefinition def) {
        if (def == null || def.riddle == null || def.riddle.targetBiomes == null) return false;
        Optional<RegistryKey<Biome>> keyOpt = player.getWorld().getBiome(player.getBlockPos()).getKey();
        if (keyOpt.isEmpty()) return false;
        String currentBiome = keyOpt.get().getValue().toString();
        return def.riddle.targetBiomes.contains(currentBiome);
    }

    private static void playSuccessSound(ServerPlayerEntity player) {
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_VILLAGER_YES, SoundCategory.PLAYERS, 0.9f, 1.15f);
    }

    private static void playFailSound(ServerPlayerEntity player) {
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_CHAIN_BREAK, SoundCategory.PLAYERS, 0.9f, 0.85f);
    }
}
