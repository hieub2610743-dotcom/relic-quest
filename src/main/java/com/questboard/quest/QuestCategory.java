package com.questboard.quest;

import net.minecraft.util.Identifier;

public enum QuestCategory {
    SLAY("slay", "Săn Quái", "textures/quest/gietquaivat.png", 0xFF8E2424, 0xFFE6C8BA),
    GATHER("gather", "Thu Thập", "textures/quest/thuthap.png", 0xFF2E6A3D, 0xFFCFE6D4),
    RIDDLE("riddle", "Giải Đố", "textures/quest/giaido.png", 0xFF693E8E, 0xFFDED0EC),
    RELIC("relic", "Tìm Di Vật", "textures/quest/findrelic.png", 0xFFC59326, 0xFFF2E2B8);

    private final String id;
    private final String displayName;
    private final Identifier textureId;
    private final int sealColor;
    private final int accentLight;

    QuestCategory(String id, String displayName, String texturePath, int sealColor, int accentLight) {
        this.id = id;
        this.displayName = displayName;
        this.textureId = new Identifier("noticeboardquests", texturePath);
        this.sealColor = sealColor;
        this.accentLight = accentLight;
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Identifier getTextureId() {
        return textureId;
    }

    public int getSealColor() {
        return sealColor;
    }

    public int getAccentLight() {
        return accentLight;
    }

    public static QuestCategory fromString(String s) {
        if (s == null) return SLAY;
        for (QuestCategory c : values()) {
            if (c.name().equalsIgnoreCase(s) || c.id.equalsIgnoreCase(s)) {
                return c;
            }
        }
        return SLAY;
    }
}
