package com.questboard.quest;

public enum QuestRank {
    D("D", "Đồng", 0xFF8C6A4A, 0xFFF0DCC0),
    C("C", "Sắt Lam", 0xFF4F6F8F, 0xFFD4E5F5),
    B("B", "Lục Bảo", 0xFF2F7D57, 0xFFC9EEDB),
    A("A", "Tím Hoàng Gia", 0xFF7542A0, 0xFFE9D2FA),
    S("S", "Vàng Thần Thoại", 0xFFD4A028, 0xFFFFF0B8);

    private final String code;
    private final String label;
    private final int badgeColor;
    private final int textColor;

    QuestRank(String code, String label, int badgeColor, int textColor) {
        this.code = code;
        this.label = label;
        this.badgeColor = badgeColor;
        this.textColor = textColor;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }

    public int getBadgeColor() {
        return badgeColor;
    }

    public int getTextColor() {
        return textColor;
    }

    public static QuestRank fromString(String s) {
        if (s == null) return D;
        for (QuestRank r : values()) {
            if (r.name().equalsIgnoreCase(s) || r.code.equalsIgnoreCase(s)) {
                return r;
            }
        }
        return D;
    }
}
