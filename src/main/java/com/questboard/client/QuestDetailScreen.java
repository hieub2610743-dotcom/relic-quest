package com.questboard.client;

import com.questboard.network.BoardViewData;
import com.questboard.network.QuestNetworking;
import com.questboard.quest.QuestCategory;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class QuestDetailScreen extends Screen {
    private final BoardViewData data;
    private final int slotIndex;
    private final BoardViewData.SlotView slot;
    private final long serverClockOffsetMs;

    private int panelX, panelY, panelW, panelH;
    private int cardX, cardY, cardW, cardH;
    private int sheetX, sheetY, sheetW, sheetH;

    private int backBtnX, backBtnY, backBtnW, backBtnH;
    private int prevBtnX, prevBtnY, navBtnW, navBtnH;
    private int nextBtnX, nextBtnY;
    private int primaryBtnX, primaryBtnY, primaryBtnW, primaryBtnH;
    private int cancelBtnX, cancelBtnY, cancelBtnW, cancelBtnH;

    private TextFieldWidget answerField;
    private int fieldBoxX, fieldBoxY, fieldBoxW, fieldBoxH;
    private int submitBtnX, submitBtnY, submitBtnW, submitBtnH;
    private int biomeBtnX, biomeBtnY, biomeBtnW, biomeBtnH;
    private final List<ChoiceBtn> choiceBtns = new ArrayList<>();
    private final List<ItemSlotRect> rewardRects = new ArrayList<>();

    private record ChoiceBtn(int index, int x, int y, int w, int h, String label) {}
    private record ItemSlotRect(ItemStack stack, int x, int y) {}

    public QuestDetailScreen(BoardViewData data, int slotIndex) {
        super(Text.literal("Chi Tiết Nhiệm Vụ"));
        this.data = data;
        this.slotIndex = Math.max(0, Math.min(Math.max(0, data.slots.size() - 1), slotIndex));
        this.slot = data.slots.isEmpty() ? null : data.slots.get(this.slotIndex);
        this.serverClockOffsetMs = data.serverNowEpochMs - System.currentTimeMillis();
    }

    @Override
    protected void init() {
        choiceBtns.clear();
        rewardRects.clear();
        answerField = null;

        panelW = Math.min(444, this.width - 14);
        panelH = Math.min(256, this.height - 12);
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;

        int contentTop = panelY + 32;
        int contentBottom = panelY + panelH - 31;
        int contentH = Math.max(120, contentBottom - contentTop);

        cardH = contentH - 2;
        cardW = Math.round(cardH * (264.0f / 408.0f));
        if (cardW > 122) {
            cardW = 122;
            cardH = Math.round(cardW * (408.0f / 264.0f));
        }
        cardX = panelX + 10;
        cardY = contentTop + (contentH - cardH) / 2;

        sheetX = cardX + cardW + 8;
        sheetY = contentTop;
        sheetW = (panelX + panelW - 10) - sheetX;
        sheetH = contentH;

        int btnY = panelY + panelH - 25;
        backBtnW = 60;
        backBtnH = 18;
        backBtnX = panelX + 10;
        backBtnY = btnY;

        navBtnW = 18;
        navBtnH = 18;
        prevBtnX = backBtnX + backBtnW + 5;
        prevBtnY = btnY;
        nextBtnX = prevBtnX + navBtnW + 30;
        nextBtnY = btnY;

        primaryBtnW = 104;
        primaryBtnH = 18;
        primaryBtnX = panelX + panelW - primaryBtnW - 10;
        primaryBtnY = btnY;

        cancelBtnW = 46;
        cancelBtnH = 18;
        cancelBtnX = primaryBtnX - cancelBtnW - 5;
        cancelBtnY = btnY;

        if (slot != null && slot.category == QuestCategory.RIDDLE && !slot.riddleSolved && slot.status == BoardViewData.Status.ACTIVE) {
            String rt = slot.riddleType == null ? "" : slot.riddleType.toUpperCase();
            int riddleControlsY = sheetY + sheetH - 73;
            if ("MULTIPLE_CHOICE".equals(rt) || "MULTI_QUIZ".equals(rt)) {
                int cols = 2;
                int gapX = 5;
                int gapY = 3;
                int cw = (sheetW - 18 - gapX) / cols;
                int ch = 17;
                int baseY = sheetY + sheetH - 68;
                for (int i = 0; i < Math.min(4, slot.riddleChoices.size()); i++) {
                    int col = i % cols;
                    int row = i / cols;
                    choiceBtns.add(new ChoiceBtn(i,
                            sheetX + 9 + col * (cw + gapX),
                            baseY + row * (ch + gapY),
                            cw, ch, slot.riddleChoices.get(i)));
                }
            } else if ("PASSCODE".equals(rt) || "DYNAMIC_CAESAR".equals(rt)) {
                submitBtnW = 68;
                submitBtnH = 18;
                fieldBoxX = sheetX + 9;
                fieldBoxY = riddleControlsY + 14;
                fieldBoxW = sheetW - 18 - submitBtnW - 5;
                fieldBoxH = 18;
                submitBtnX = fieldBoxX + fieldBoxW + 5;
                submitBtnY = fieldBoxY;

                answerField = new TextFieldWidget(this.textRenderer,
                        fieldBoxX + 5, fieldBoxY + 5, fieldBoxW - 10, fieldBoxH - 6,
                        Text.literal("Nhập mật mã"));
                answerField.setMaxLength(32);
                answerField.setDrawsBackground(false);
                answerField.setEditableColor(0x2B1A10);
                this.addDrawableChild(answerField);
                this.setInitialFocus(answerField);
            } else if ("BIOME_CHECK".equals(rt)) {
                biomeBtnW = 132;
                biomeBtnH = 18;
                biomeBtnX = sheetX + 9;
                biomeBtnY = riddleControlsY + 14;
            }
        }

        // Cache reward item positions
        if (slot != null) {
            int ry = sheetY + sheetH - 22;
            int rx = sheetX + 74;
            for (ItemStack st : slot.rewardStacks) {
                if (rx + 18 > sheetX + sheetW - 52) break;
                rewardRects.add(new ItemSlotRect(st, rx, ry));
                rx += 20;
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, this.width, this.height, 0xB0130C07);
        MedievalUiHelper.drawWoodPanel(ctx, panelX, panelY, panelW, panelH);

        if (slot == null) {
            ctx.drawCenteredTextWithShadow(this.textRenderer, "Không tìm thấy dữ liệu nhiệm vụ.", panelX + panelW / 2, panelY + panelH / 2, 0xFFE8D8B8);
            return;
        }

        // Header bar
        MedievalUiHelper.drawRibbon(ctx, this.textRenderer, panelX + 10, panelY + 8,
                Math.min(240, panelW - 138), 19,
                "CHI TIẾT HỢP ĐỒNG • HẠNG " + slot.rank.getCode(),
                0xFF5D3A1F, 0xFFCFA55C, 0xFFFFEAB4);

        long remainingMs = Math.max(0L, data.nextResetEpochMs - (System.currentTimeMillis() + serverClockOffsetMs));
        String timerStr = "Reset: " + MedievalUiHelper.formatCountdown(remainingMs);
        int tw = Math.max(96, this.textRenderer.getWidth(timerStr) + 12);
        MedievalUiHelper.drawRibbon(ctx, this.textRenderer, panelX + panelW - tw - 10, panelY + 8, tw, 19,
                timerStr, 0xFF281A10, 0xFF9C763B, 0xFFE8CE8B);

        // Left parchment poster card (full artwork untouched!)
        ctx.fill(cardX + 3, cardY + 3, cardX + cardW + 3, cardY + cardH + 3, 0x66000000);
        ctx.drawTexture(slot.category.getTextureId(), cardX, cardY, cardW, cardH, 0.0f, 0.0f, 264, 408, 264, 408);
        MedievalUiHelper.drawRankBadge(ctx, this.textRenderer, cardX + cardW - 20, cardY + 4, 17, slot.rank);
        int catW = Math.min(cardW - 28, this.textRenderer.getWidth(slot.category.getDisplayName()) + 8);
        MedievalUiHelper.drawRibbon(ctx, this.textRenderer, cardX + 4, cardY + 4, catW, 13,
                slot.category.getDisplayName(), slot.category.getSealColor(), 0xFFD9BA7A, 0xFFFFF5DE);

        // Right aged parchment reading sheet
        MedievalUiHelper.drawParchmentSheet(ctx, sheetX, sheetY, sheetW, sheetH);

        // Title & Status Stamp
        int statusW = 74;
        MedievalUiHelper.drawStatusStamp(ctx, this.textRenderer, sheetX + sheetW - statusW - 7, sheetY + 6, statusW, 13, slot.status);
        ctx.drawText(this.textRenderer, this.textRenderer.trimToWidth(slot.title, sheetW - statusW - 20),
                sheetX + 9, sheetY + 8, 0xFF2B180A, false);

        // Ink divider
        ctx.fill(sheetX + 8, sheetY + 21, sheetX + sheetW - 8, sheetY + 22, 0xFF8B6B44);

        // Lore text
        int cy = MedievalUiHelper.drawWrappedText(ctx, this.textRenderer, slot.lore,
                sheetX + 9, sheetY + 25, sheetW - 18, 0xFF5A3D22, 9, 3);

        // Objective text
        cy = Math.max(cy + 2, sheetY + 52);
        cy = MedievalUiHelper.drawWrappedText(ctx, this.textRenderer, "Mục tiêu: " + slot.objectiveText,
                sheetX + 9, cy, sheetW - 18, 0xFF2D1908, 9, 2);
        cy += 2;

        // Progress bars
        if (!slot.progressLines.isEmpty()) {
            int pCount = slot.progressLines.size();
            if (pCount <= 2) {
                for (BoardViewData.ProgressLine pl : slot.progressLines) {
                    int barColor = pl.current >= pl.target ? 0xFF3E9E56 : 0xFFAE7728;
                    String pLabel = pl.label + ": " + pl.current + "/" + pl.target;
                    int lw = Math.min(sheetW - 96, this.textRenderer.getWidth(pLabel) + 4);
                    ctx.drawText(this.textRenderer, this.textRenderer.trimToWidth(pLabel, sheetW - 92),
                            sheetX + 9, cy + 1, 0xFF3B2412, false);
                    MedievalUiHelper.drawProgressBar(ctx, sheetX + 12 + lw, cy + 1, Math.max(36, sheetW - 22 - lw), 8, pl.current, pl.target, barColor);
                    cy += 11;
                }
            } else {
                // Compact 2-column grid for 3 targets
                int halfW = (sheetW - 22) / 2;
                for (int i = 0; i < pCount; i++) {
                    BoardViewData.ProgressLine pl = slot.progressLines.get(i);
                    int col = i % 2;
                    int row = i / 2;
                    int px = sheetX + 9 + col * (halfW + 4);
                    int py = cy + row * 18;
                    int barColor = pl.current >= pl.target ? 0xFF3E9E56 : 0xFFAE7728;
                    ctx.drawText(this.textRenderer, this.textRenderer.trimToWidth(pl.label + " " + pl.current + "/" + pl.target, halfW),
                            px, py, 0xFF3B2412, false);
                    MedievalUiHelper.drawProgressBar(ctx, px, py + 9, halfW, 6, pl.current, pl.target, barColor);
                }
                cy += ((pCount + 1) / 2) * 18;
            }
        }

        // Interactive Riddle Section
        if (slot.category == QuestCategory.RIDDLE && slot.riddlePrompt != null && !slot.riddlePrompt.isEmpty()) {
            ctx.fill(sheetX + 8, cy + 1, sheetX + sheetW - 8, cy + 2, 0x668B6B44);
            cy += 4;
            int maxPromptLines = ("MULTIPLE_CHOICE".equals(slot.riddleType) || "MULTI_QUIZ".equals(slot.riddleType)) ? 3 : 4;
            cy = MedievalUiHelper.drawWrappedText(ctx, this.textRenderer, slot.riddlePrompt,
                    sheetX + 9, cy, sheetW - 18, 0xFF42214F, 9, maxPromptLines);

            if (slot.status == BoardViewData.Status.ACTIVE && !slot.riddleSolved) {
                if ("MULTI_QUIZ".equals(slot.riddleType)) {
                    ctx.drawText(this.textRenderer, "Tiến độ: Câu " + (slot.quizStep + 1) + "/" + slot.quizTotal + " | Sai: " + slot.attemptsUsed + "/" + slot.maxAttempts,
                            sheetX + 9, sheetY + sheetH - 78, 0xFF6B3E80, false);
                } else if (slot.maxAttempts > 0 && ("MULTIPLE_CHOICE".equals(slot.riddleType) || "PASSCODE".equals(slot.riddleType) || "DYNAMIC_CAESAR".equals(slot.riddleType))) {
                    ctx.drawText(this.textRenderer, "Lượt thử còn: " + Math.max(0, slot.maxAttempts - slot.attemptsUsed) + "/" + slot.maxAttempts,
                            sheetX + 9, sheetY + sheetH - 78, 0xFF7D3E24, false);
                }

                for (ChoiceBtn cb : choiceBtns) {
                    boolean hov = MedievalUiHelper.isInside(mouseX, mouseY, cb.x, cb.y, cb.w, cb.h);
                    MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, cb.x, cb.y, cb.w, cb.h,
                            this.textRenderer.trimToWidth(cb.label, cb.w - 6),
                            hov, true, 0xFF5E416E, 0xFF7F5896, 0xFFD0A95E);
                }

                if (answerField != null) {
                    ctx.fill(fieldBoxX, fieldBoxY, fieldBoxX + fieldBoxW, fieldBoxY + fieldBoxH, 0xFF5A3D22);
                    ctx.fill(fieldBoxX + 1, fieldBoxY + 1, fieldBoxX + fieldBoxW - 1, fieldBoxY + fieldBoxH - 1, 0xFFFFF8E6);
                    if (answerField.getText().isEmpty() && !answerField.isFocused()) {
                        ctx.drawText(this.textRenderer, "Nhập đáp án...", fieldBoxX + 5, fieldBoxY + 5, 0xFF9C8970, false);
                    }
                    boolean hovSub = MedievalUiHelper.isInside(mouseX, mouseY, submitBtnX, submitBtnY, submitBtnW, submitBtnH);
                    MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, submitBtnX, submitBtnY, submitBtnW, submitBtnH,
                            "Xác Nhận", hovSub, true, 0xFF5E416E, 0xFF7F5896, 0xFFD4AD6A);
                }

                if ("BIOME_CHECK".equals(slot.riddleType)) {
                    boolean hovB = MedievalUiHelper.isInside(mouseX, mouseY, biomeBtnX, biomeBtnY, biomeBtnW, biomeBtnH);
                    MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, biomeBtnX, biomeBtnY, biomeBtnW, biomeBtnH,
                            "Kiểm Tra Vị Trí", hovB, true, 0xFF2D665F, 0xFF3E8A80, 0xFF8CD6C8);
                }
            } else if (slot.status == BoardViewData.Status.AVAILABLE) {
                ctx.drawText(this.textRenderer, "Hãy nhấn 'Nhận Nhiệm Vụ' để bắt đầu giải đố!",
                        sheetX + 9, sheetY + sheetH - 42, 0xFF7A4E22, false);
            } else if (slot.riddleSolved && slot.status == BoardViewData.Status.READY) {
                ctx.drawText(this.textRenderer, "✓ Đã giải thành công! Nhấn 'Trả Nhiệm Vụ'.",
                        sheetX + 9, sheetY + sheetH - 42, 0xFF1F6E32, false);
            }
        }

        // Server feedback message (above rewards strip)
        if (data.feedbackMessage != null && !data.feedbackMessage.isEmpty()) {
            int fCol = data.feedbackError ? 0xFF9C2222 : 0xFF1D6E33;
            String trimmed = this.textRenderer.trimToWidth(data.feedbackMessage, sheetW - 18);
            ctx.drawText(this.textRenderer, trimmed, sheetX + 9, sheetY + sheetH - 34, fCol, false);
        }

        // Rewards strip at bottom of reading sheet
        int rLineY = sheetY + sheetH - 25;
        ctx.fill(sheetX + 8, rLineY, sheetX + sheetW - 8, rLineY + 1, 0xFF8B6B44);
        ctx.drawText(this.textRenderer, "Phần thưởng:", sheetX + 9, sheetY + sheetH - 17, 0xFF452A14, false);

        ItemStack hoveredStack = null;
        for (ItemSlotRect ir : rewardRects) {
            ctx.fill(ir.x - 1, ir.y - 1, ir.x + 17, ir.y + 17, 0xFF8B6B44);
            ctx.fill(ir.x, ir.y, ir.x + 16, ir.y + 16, 0xFFD9C398);
            ctx.drawItem(ir.stack, ir.x, ir.y);
            ctx.drawItemInSlot(this.textRenderer, ir.stack, ir.x, ir.y);
            if (MedievalUiHelper.isInside(mouseX, mouseY, ir.x, ir.y, 16, 16)) {
                hoveredStack = ir.stack;
            }
        }

        String xpTxt = "+" + slot.xpReward + " XP";
        int xpX = sheetX + sheetW - this.textRenderer.getWidth(xpTxt) - 9;
        String longCoinTxt = formatLongCoins(slot.goldReward, slot.silverReward, slot.coinReward);
        String shortCoinTxt = formatShortCoins(slot.goldReward, slot.silverReward, slot.coinReward);
        if (!longCoinTxt.isEmpty()) {
            int coinX = rewardRects.isEmpty() ? sheetX + 74 : rewardRects.get(rewardRects.size() - 1).x + 22;
            String displayTxt = coinX + this.textRenderer.getWidth(longCoinTxt) + 4 <= xpX ? longCoinTxt : shortCoinTxt;
            if (coinX + this.textRenderer.getWidth(displayTxt) + 4 <= xpX) {
                ctx.drawText(this.textRenderer, displayTxt, coinX, sheetY + sheetH - 17, 0xFF8C4A1C, false);
            }
        }
        ctx.drawText(this.textRenderer, xpTxt, xpX, sheetY + sheetH - 17, 0xFF28733C, false);

        // Bottom bar buttons
        boolean hovBack = MedievalUiHelper.isInside(mouseX, mouseY, backBtnX, backBtnY, backBtnW, backBtnH);
        MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, backBtnX, backBtnY, backBtnW, backBtnH,
                "Quay Lại", hovBack, true, 0xFF5A402A, 0xFF7D5A3B, 0xFFB89254);

        boolean canPrev = slotIndex > 0;
        boolean hovPrev = MedievalUiHelper.isInside(mouseX, mouseY, prevBtnX, prevBtnY, navBtnW, navBtnH);
        MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, prevBtnX, prevBtnY, navBtnW, navBtnH,
                "<", hovPrev, canPrev, 0xFF4B3422, 0xFF6E4E34, 0xFFB89254);

        String idxStr = (slotIndex + 1) + "/" + data.slots.size();
        ctx.drawCenteredTextWithShadow(this.textRenderer, idxStr, prevBtnX + navBtnW + 15, prevBtnY + 5, 0xFFE8D3A6);

        boolean canNext = slotIndex < data.slots.size() - 1;
        boolean hovNext = MedievalUiHelper.isInside(mouseX, mouseY, nextBtnX, nextBtnY, navBtnW, navBtnH);
        MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, nextBtnX, nextBtnY, navBtnW, navBtnH,
                ">", hovNext, canNext, 0xFF4B3422, 0xFF6E4E34, 0xFFB89254);

        // Action buttons depending on status
        boolean hovPrimary = MedievalUiHelper.isInside(mouseX, mouseY, primaryBtnX, primaryBtnY, primaryBtnW, primaryBtnH);
        boolean hovCancel = MedievalUiHelper.isInside(mouseX, mouseY, cancelBtnX, cancelBtnY, cancelBtnW, cancelBtnH);
        switch (slot.status) {
            case AVAILABLE -> MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, primaryBtnX, primaryBtnY, primaryBtnW, primaryBtnH,
                    "Nhận Nhiệm Vụ", hovPrimary, true, 0xFF2D6A42, 0xFF3E8E5A, 0xFFD9BA6E);
            case ACTIVE -> {
                MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, cancelBtnX, cancelBtnY, cancelBtnW, cancelBtnH,
                        "Hủy", hovCancel, true, 0xFF73302A, 0xFF99423A, 0xFFC78E6B);
                MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, primaryBtnX, primaryBtnY, primaryBtnW, primaryBtnH,
                        "Chưa Hoàn Thành", false, false, 0xFF4A4038, 0xFF4A4038, 0xFF6E6258);
            }
            case READY -> {
                MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, cancelBtnX, cancelBtnY, cancelBtnW, cancelBtnH,
                        "Hủy", hovCancel, true, 0xFF73302A, 0xFF99423A, 0xFFC78E6B);
                MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, primaryBtnX, primaryBtnY, primaryBtnW, primaryBtnH,
                        "★ Trả Nhiệm Vụ", hovPrimary, true, 0xFF2B7A43, 0xFF3CA35B, 0xFFF7D560);
            }
            case COMPLETED -> MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, primaryBtnX, primaryBtnY, primaryBtnW, primaryBtnH,
                    "Đã Hoàn Thành", false, false, 0xFF4A4038, 0xFF4A4038, 0xFF6E6258);
        }

        // Render widgets (answerField)
        super.render(ctx, mouseX, mouseY, delta);

        // Render item tooltip strictly on top of everything
        if (hoveredStack != null) {
            ctx.drawItemTooltip(this.textRenderer, hoveredStack, mouseX, mouseY);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && slot != null) {
            if (MedievalUiHelper.isInside(mouseX, mouseY, backBtnX, backBtnY, backBtnW, backBtnH)) {
                playPageTurn();
                MinecraftClient.getInstance().setScreen(new QuestBoardScreen(data));
                return true;
            }
            if (slotIndex > 0 && MedievalUiHelper.isInside(mouseX, mouseY, prevBtnX, prevBtnY, navBtnW, navBtnH)) {
                playPageTurn();
                MinecraftClient.getInstance().setScreen(new QuestDetailScreen(data, slotIndex - 1));
                return true;
            }
            if (slotIndex < data.slots.size() - 1 && MedievalUiHelper.isInside(mouseX, mouseY, nextBtnX, nextBtnY, navBtnW, navBtnH)) {
                playPageTurn();
                MinecraftClient.getInstance().setScreen(new QuestDetailScreen(data, slotIndex + 1));
                return true;
            }

            if (slot.status == BoardViewData.Status.AVAILABLE && MedievalUiHelper.isInside(mouseX, mouseY, primaryBtnX, primaryBtnY, primaryBtnW, primaryBtnH)) {
                playClick();
                sendSlotAction(QuestNetworking.ACCEPT_QUEST_C2S);
                return true;
            }
            if (slot.status == BoardViewData.Status.READY && MedievalUiHelper.isInside(mouseX, mouseY, primaryBtnX, primaryBtnY, primaryBtnW, primaryBtnH)) {
                playClick();
                sendSlotAction(QuestNetworking.TURN_IN_QUEST_C2S);
                return true;
            }
            if ((slot.status == BoardViewData.Status.ACTIVE || slot.status == BoardViewData.Status.READY)
                    && MedievalUiHelper.isInside(mouseX, mouseY, cancelBtnX, cancelBtnY, cancelBtnW, cancelBtnH)) {
                playClick();
                sendSlotAction(QuestNetworking.ABANDON_QUEST_C2S);
                return true;
            }

            for (ChoiceBtn cb : choiceBtns) {
                if (MedievalUiHelper.isInside(mouseX, mouseY, cb.x, cb.y, cb.w, cb.h)) {
                    playClick();
                    sendRiddleAnswer(String.valueOf(cb.index));
                    return true;
                }
            }

            if (answerField != null && MedievalUiHelper.isInside(mouseX, mouseY, submitBtnX, submitBtnY, submitBtnW, submitBtnH)) {
                playClick();
                sendRiddleAnswer(answerField.getText());
                return true;
            }

            if (slot.status == BoardViewData.Status.ACTIVE && "BIOME_CHECK".equals(slot.riddleType)
                    && MedievalUiHelper.isInside(mouseX, mouseY, biomeBtnX, biomeBtnY, biomeBtnW, biomeBtnH)) {
                playClick();
                sendRiddleAnswer("check");
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (answerField != null && answerField.isFocused()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                this.close();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                playClick();
                sendRiddleAnswer(answerField.getText());
                return true;
            }
            return answerField.keyPressed(keyCode, scanCode, modifiers);
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void sendSlotAction(net.minecraft.util.Identifier channel) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBlockPos(data.boardPos);
        buf.writeInt(slotIndex);
        ClientPlayNetworking.send(channel, buf);
    }

    private void sendRiddleAnswer(String answer) {
        PacketByteBuf buf = PacketByteBufs.create();
        buf.writeBlockPos(data.boardPos);
        buf.writeInt(slotIndex);
        buf.writeString(answer == null ? "" : answer, 128);
        ClientPlayNetworking.send(QuestNetworking.SUBMIT_RIDDLE_C2S, buf);
    }

    private void playPageTurn() {
        MinecraftClient.getInstance().getSoundManager()
                .play(PositionedSoundInstance.master(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.0f));
    }

    private void playClick() {
        MinecraftClient.getInstance().getSoundManager()
                .play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static String formatLongCoins(int gold, int silver, int copper) {
        StringBuilder sb = new StringBuilder();
        if (gold > 0) sb.append(gold).append(" Vàng");
        if (silver > 0) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(silver).append(" Bạc");
        }
        if (copper > 0) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(copper).append(" Xu Đồng");
        }
        return sb.toString();
    }

    private static String formatShortCoins(int gold, int silver, int copper) {
        StringBuilder sb = new StringBuilder();
        if (gold > 0) sb.append(gold).append("V");
        if (silver > 0) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(silver).append("B");
        }
        if (copper > 0) {
            if (sb.length() > 0) sb.append(" ");
            sb.append(copper).append("đ");
        }
        return sb.toString();
    }
}
