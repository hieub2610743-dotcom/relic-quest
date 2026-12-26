package com.questboard.client;

import com.questboard.network.BoardViewData;
import com.questboard.quest.QuestRank;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;

import java.util.List;

public class MedievalUiHelper {

    public static void drawWoodPanel(DrawContext ctx, int x, int y, int w, int h) {
        // Drop shadow
        ctx.fill(x + 3, y + 3, x + w + 3, y + h + 3, 0x88000000);
        // Outer iron/oak edge
        ctx.fill(x, y, x + w, y + h, 0xFF1F120A);
        // Oak plank frame
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF472C1A);
        // Top-left warm bevel highlight
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF6B462C);
        ctx.fill(x + 1, y + 1, x + 2, y + h - 1, 0xFF6B462C);
        // Bottom-right dark bevel
        ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0xFF28160B);
        ctx.fill(x + w - 2, y + 1, x + w - 1, y + h - 1, 0xFF28160B);
        // Aged bronze inner trim
        ctx.fill(x + 4, y + 4, x + w - 4, y + h - 4, 0xFF9C763B);
        // Recessed dark oak interior
        ctx.fill(x + 5, y + 5, x + w - 5, y + h - 5, 0xFF2F1D12);
        // Subtle horizontal wood plank lines
        for (int py = y + 19; py < y + h - 6; py += 16) {
            ctx.fill(x + 6, py, x + w - 6, py + 1, 0x33180D06);
            ctx.fill(x + 6, py + 1, x + w - 6, py + 2, 0x2269452B);
        }
        // Corner iron rivets
        drawRivet(ctx, x + 7, y + 7);
        drawRivet(ctx, x + w - 10, y + 7);
        drawRivet(ctx, x + 7, y + h - 10);
        drawRivet(ctx, x + w - 10, y + h - 10);
    }

    private static void drawRivet(DrawContext ctx, int x, int y) {
        ctx.fill(x, y, x + 3, y + 3, 0xFF3E3B39);
        ctx.fill(x, y, x + 2, y + 2, 0xFF7D7872);
        ctx.fill(x, y, x + 1, y + 1, 0xFFB0AAA2);
    }

    public static void drawParchmentSheet(DrawContext ctx, int x, int y, int w, int h) {
        ctx.fill(x + 2, y + 2, x + w + 2, y + h + 2, 0x55000000);
        // Ink border
        ctx.fill(x, y, x + w, y + h, 0xFF4A311B);
        // Warm aged edge
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFCBB182);
        // Inner bright cream parchment
        ctx.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFF0E1BD);
        // Subtle top-to-bottom tint edge
        ctx.fill(x + 3, y + 3, x + w - 3, y + 6, 0x33B0915B);
        ctx.fill(x + 3, y + h - 6, x + w - 3, y + h - 3, 0x44A07F4B);
        // Soft ruled horizontal writing lines
        for (int ly = y + 26; ly < y + h - 28; ly += 12) {
            ctx.fill(x + 8, ly, x + w - 8, ly + 1, 0x1A6B4C2E);
        }
    }

    public static void drawMedievalButton(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h,
                                          String label, boolean hovered, boolean enabled,
                                          int baseFill, int hoverFill, int borderColor) {
        int bg = !enabled ? 0xFF4A4038 : (hovered ? hoverFill : baseFill);
        int bdr = !enabled ? 0xFF695E54 : (hovered ? 0xFFF5D57C : borderColor);
        int txtCol = !enabled ? 0xFFB2A699 : (hovered ? 0xFFFFF5D1 : 0xFFF4E6C5);

        ctx.fill(x + 1, y + 1, x + w + 1, y + h + 1, 0x55000000);
        ctx.fill(x, y, x + w, y + h, bdr);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, bg);
        if (enabled) {
            ctx.fill(x + 1, y + 1, x + w - 1, y + 2, 0x38FFFFFF);
            ctx.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, 0x44000000);
        }
        int tw = tr.getWidth(label);
        int ty = y + (h - tr.fontHeight) / 2 + 1;
        ctx.drawText(tr, label, x + (w - tw) / 2, ty, txtCol, true);
    }

    public static void drawRankBadge(DrawContext ctx, TextRenderer tr, int x, int y, int size, QuestRank rank) {
        int fill = rank.getBadgeColor();
        ctx.fill(x, y, x + size, y + size, 0xFF1F130A);
        ctx.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xFFE3C070);
        ctx.fill(x + 2, y + 2, x + size - 2, y + size - 2, fill);
        ctx.fill(x + 2, y + 2, x + size - 2, y + 3, 0x55FFFFFF);
        String code = rank.getCode();
        int tw = tr.getWidth(code);
        ctx.drawText(tr, code, x + (size - tw) / 2, y + (size - tr.fontHeight) / 2 + 1, rank.getTextColor(), true);
    }

    public static void drawRibbon(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h,
                                  String text, int bgColor, int borderColor, int textColor) {
        ctx.fill(x, y, x + w, y + h, borderColor);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, bgColor);
        ctx.fill(x + 1, y + 1, x + w - 1, y + 2, 0x30FFFFFF);
        int tw = tr.getWidth(text);
        ctx.drawText(tr, text, x + (w - tw) / 2, y + (h - tr.fontHeight) / 2 + 1, textColor, true);
    }

    public static void drawStatusStamp(DrawContext ctx, TextRenderer tr, int x, int y, int w, int h, BoardViewData.Status status) {
        switch (status) {
            case AVAILABLE -> drawRibbon(ctx, tr, x, y, w, h, "CHƯA NHẬN", 0xFF6A4E34, 0xFFD4AD6A, 0xFFFFEFC8);
            case ACTIVE -> drawRibbon(ctx, tr, x, y, w, h, "ĐANG LÀM", 0xFF335B82, 0xFF7CB2DE, 0xFFE3F2FF);
            case READY -> drawRibbon(ctx, tr, x, y, w, h, "SẴN SÀNG TRẢ", 0xFF287344, 0xFF72D696, 0xFFE8FFEF);
            case COMPLETED -> drawRibbon(ctx, tr, x, y, w, h, "HOÀN THÀNH", 0xFF4F4A45, 0xFF9C938B, 0xFFDCD3CB);
        }
    }

    public static void drawProgressBar(DrawContext ctx, int x, int y, int w, int h, int current, int target, int fillColor) {
        ctx.fill(x, y, x + w, y + h, 0xFF4A311B);
        ctx.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF261910);
        float pct = target <= 0 ? 1.0f : Math.max(0.0f, Math.min(1.0f, (float) current / target));
        int fillW = Math.round((w - 2) * pct);
        if (fillW > 0) {
            ctx.fill(x + 1, y + 1, x + 1 + fillW, y + h - 1, fillColor);
            ctx.fill(x + 1, y + 1, x + 1 + fillW, y + 2, 0x44FFFFFF);
        }
    }

    public static int drawWrappedText(DrawContext ctx, TextRenderer tr, String text, int x, int y,
                                      int maxW, int color, int lineHeight, int maxLines) {
        if (text == null || text.isEmpty()) return y;
        String[] paragraphs = text.split("\n");
        int curY = y;
        int drawn = 0;
        for (String p : paragraphs) {
            List<OrderedText> lines = tr.wrapLines(Text.literal(p), maxW);
            for (OrderedText line : lines) {
                if (drawn >= maxLines) return curY;
                ctx.drawText(tr, line, x, curY, color, false);
                curY += lineHeight;
                drawn++;
            }
        }
        return curY;
    }

    public static String formatCountdown(long remainingMs) {
        long totalSec = Math.max(0L, remainingMs / 1000L);
        long h = totalSec / 3600L;
        long m = (totalSec % 3600L) / 60L;
        long s = totalSec % 60L;
        return String.format("%02d:%02d:%02d", h, m, s);
    }

    public static boolean isInside(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
}
