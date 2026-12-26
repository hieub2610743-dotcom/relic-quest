package com.questboard.client;

import com.questboard.network.BoardViewData;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class QuestBoardScreen extends Screen {
    private final BoardViewData data;
    private final long serverClockOffsetMs;

    private int panelX, panelY, panelW, panelH;
    private int closeBtnX, closeBtnY, closeBtnW, closeBtnH;
    private final List<CardRect> cards = new ArrayList<>();

    private record CardRect(int slotIndex, int x, int y, int w, int h) {}

    public QuestBoardScreen(BoardViewData data) {
        super(Text.literal("Bảng Nhiệm Vụ Hội Mạo Hiểm"));
        this.data = data;
        this.serverClockOffsetMs = data.serverNowEpochMs - System.currentTimeMillis();
    }

    @Override
    protected void init() {
        panelW = Math.min(436, this.width - 16);
        panelH = Math.min(248, this.height - 14);
        panelX = (this.width - panelW) / 2;
        panelY = (this.height - panelH) / 2;

        closeBtnW = 74;
        closeBtnH = 18;
        closeBtnX = panelX + panelW - closeBtnW - 12;
        closeBtnY = panelY + panelH - closeBtnH - 9;

        cards.clear();
        int count = data.slots.size();
        if (count > 0) {
            int maxAreaW = panelW - 28;
            int maxAreaH = panelH - 76;
            int gap = Math.min(16, Math.max(8, (maxAreaW - 3 * 92) / 2));
            int cardH = Math.min(168, maxAreaH);
            int cardW = Math.round(cardH * (264.0f / 408.0f));
            if (cardW * count + gap * (count - 1) > maxAreaW) {
                cardW = (maxAreaW - gap * (count - 1)) / count;
                cardH = Math.round(cardW * (408.0f / 264.0f));
            }
            int totalW = cardW * count + gap * (count - 1);
            int startX = panelX + (panelW - totalW) / 2;
            int startY = panelY + 40 + (maxAreaH - cardH) / 2;
            for (int i = 0; i < count; i++) {
                cards.add(new CardRect(i, startX + i * (cardW + gap), startY, cardW, cardH));
            }
        }
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        ctx.fill(0, 0, this.width, this.height, 0xAA130C07);
        MedievalUiHelper.drawWoodPanel(ctx, panelX, panelY, panelW, panelH);

        // Header banner
        MedievalUiHelper.drawRibbon(ctx, this.textRenderer, panelX + 12, panelY + 9,
                Math.min(230, panelW - 140), 20,
                "✦ BẢNG NHIỆM VỤ HỘI MẠO HIỂM ✦",
                0xFF5D3A1F, 0xFFCFA55C, 0xFFFFEAB4);

        // Live 24h reset countdown timer
        long remainingMs = Math.max(0L, data.nextResetEpochMs - (System.currentTimeMillis() + serverClockOffsetMs));
        String timerStr = "Làm mới: " + MedievalUiHelper.formatCountdown(remainingMs);
        int tw = Math.max(106, this.textRenderer.getWidth(timerStr) + 14);
        MedievalUiHelper.drawRibbon(ctx, this.textRenderer, panelX + panelW - tw - 12, panelY + 9, tw, 20,
                timerStr, 0xFF281A10, 0xFF9C763B, 0xFFE8CE8B);

        if (cards.isEmpty()) {
            ctx.drawCenteredTextWithShadow(this.textRenderer,
                    "Hiện chưa có tờ nhiệm vụ nào được dán.",
                    panelX + panelW / 2, panelY + panelH / 2 - 4, 0xFFE8D8B8);
        } else {
            for (CardRect rect : cards) {
                BoardViewData.SlotView slot = data.slots.get(rect.slotIndex);
                boolean hovered = MedievalUiHelper.isInside(mouseX, mouseY, rect.x, rect.y, rect.w, rect.h);
                int drawY = rect.y - (hovered ? 4 : 0);

                // Hover glow border + shadow
                ctx.fill(rect.x + 3, drawY + 5, rect.x + rect.w + 3, drawY + rect.h + 3, 0x66000000);
                if (hovered) {
                    ctx.fill(rect.x - 2, drawY - 2, rect.x + rect.w + 2, drawY + rect.h + 2, 0xCCF5CF6B);
                }

                // Draw cropped medieval parchment texture
                ctx.drawTexture(slot.category.getTextureId(),
                        rect.x, drawY, rect.w, rect.h,
                        0.0f, 0.0f, 264, 408, 264, 408);

                // Rank badge top-right
                MedievalUiHelper.drawRankBadge(ctx, this.textRenderer, rect.x + rect.w - 19, drawY + 4, 16, slot.rank);

                // Category pill top-left
                int catW = Math.min(rect.w - 26, this.textRenderer.getWidth(slot.category.getDisplayName()) + 8);
                MedievalUiHelper.drawRibbon(ctx, this.textRenderer, rect.x + 4, drawY + 4, catW, 13,
                        slot.category.getDisplayName(), slot.category.getSealColor(), 0xFFD9BA7A, 0xFFFFF5DE);

                // Compact translucent label plate at lower half (above wax seal)
                int plateX = rect.x + 6;
                int plateW = rect.w - 12;
                int plateH = 44;
                int plateY = drawY + rect.h - plateH - 22;
                ctx.fill(plateX, plateY, plateX + plateW, plateY + plateH, 0xCC29190E);
                ctx.drawBorder(plateX, plateY, plateW, plateH, hovered ? 0xFFF5D57C : 0xFFA68149);

                // Title (max 2 lines)
                MedievalUiHelper.drawWrappedText(ctx, this.textRenderer, slot.title,
                        plateX + 4, plateY + 4, plateW - 8, 0xFFFFF0C9, 9, 2);

                // XP & Coin reward tags
                String xpStr = "+" + slot.xpReward + " XP";
                ctx.drawText(this.textRenderer, xpStr, plateX + 4, plateY + 24, 0xFF9BE68E, false);
                String coinStr = formatShortCoins(slot.goldReward, slot.silverReward, slot.coinReward, true);
                if (!coinStr.isEmpty()) {
                    int xpRight = plateX + 4 + this.textRenderer.getWidth(xpStr);
                    if (xpRight + 6 + this.textRenderer.getWidth(coinStr) > plateX + plateW - 4) {
                        coinStr = formatShortCoins(slot.goldReward, slot.silverReward, slot.coinReward, false);
                    }
                    int coinColor = (slot.goldReward > 0 || slot.silverReward > 0) ? 0xFFFFD66B : 0xFFFFB56B;
                    ctx.drawText(this.textRenderer, coinStr,
                            plateX + plateW - this.textRenderer.getWidth(coinStr) - 4,
                            plateY + 24, coinColor, false);
                }

                // Status stamp inside plate bottom
                MedievalUiHelper.drawStatusStamp(ctx, this.textRenderer, plateX + 4, plateY + 34, plateW - 8, 9, slot.status);
            }
        }

        // Bottom hint
        ctx.drawText(this.textRenderer, "Nhấp vào tờ giấy để xem chi tiết & tương tác",
                panelX + 12, panelY + panelH - 21, 0xFFD4BE94, false);

        // Close button
        boolean hoverClose = MedievalUiHelper.isInside(mouseX, mouseY, closeBtnX, closeBtnY, closeBtnW, closeBtnH);
        MedievalUiHelper.drawMedievalButton(ctx, this.textRenderer, closeBtnX, closeBtnY, closeBtnW, closeBtnH,
                "Đóng", hoverClose, true, 0xFF6B3529, 0xFF8C4636, 0xFFC79B5E);

        super.render(ctx, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (MedievalUiHelper.isInside(mouseX, mouseY, closeBtnX, closeBtnY, closeBtnW, closeBtnH)) {
                playClick();
                this.close();
                return true;
            }
            for (CardRect rect : cards) {
                if (MedievalUiHelper.isInside(mouseX, mouseY, rect.x, rect.y, rect.w, rect.h)) {
                    MinecraftClient.getInstance().getSoundManager()
                            .play(PositionedSoundInstance.master(SoundEvents.ITEM_BOOK_PAGE_TURN, 1.0f));
                    MinecraftClient.getInstance().setScreen(new QuestDetailScreen(data, rect.slotIndex));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void playClick() {
        MinecraftClient.getInstance().getSoundManager()
                .play(PositionedSoundInstance.master(SoundEvents.UI_BUTTON_CLICK, 1.0f));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private static String formatShortCoins(int gold, int silver, int copper, boolean spaced) {
        String sep = spaced ? " " : "";
        StringBuilder sb = new StringBuilder();
        if (gold > 0) sb.append(gold).append("V");
        if (silver > 0) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(silver).append("B");
        }
        if (copper > 0) {
            if (sb.length() > 0) sb.append(sep);
            sb.append(copper).append("đ");
        }
        return sb.toString();
    }
}
