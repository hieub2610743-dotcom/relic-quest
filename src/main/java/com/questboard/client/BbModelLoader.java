package com.questboard.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.questboard.NoticeBoardQuestsMod;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class BbModelLoader {
    public static final Identifier MODEL_ID = new Identifier(NoticeBoardQuestsMod.MOD_ID, "models/notice_board.bbmodel");
    private static List<BbCube> cachedCubes = null;
    private static float texWidth = 256.0f;
    private static float texHeight = 256.0f;

    public static class BbFace {
        public final float u1, v1, u2, v2;

        public BbFace(float u1, float v1, float u2, float v2) {
            this.u1 = u1;
            this.v1 = v1;
            this.u2 = u2;
            this.v2 = v2;
        }
    }

    public static class BbCube {
        public final String name;
        public final float fx, fy, fz;
        public final float tx, ty, tz;
        public final float ox, oy, oz;
        public final float rx, ry, rz;
        public final boolean hasRotation;
        public final boolean emissive;
        public final Map<Direction, BbFace> faces;

        public BbCube(String name, float fx, float fy, float fz, float tx, float ty, float tz,
                      float ox, float oy, float oz, float rx, float ry, float rz,
                      boolean emissive, Map<Direction, BbFace> faces) {
            this.name = name;
            this.fx = fx;
            this.fy = fy;
            this.fz = fz;
            this.tx = tx;
            this.ty = ty;
            this.tz = tz;
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.rx = rx;
            this.ry = ry;
            this.rz = rz;
            this.hasRotation = (rx != 0.0f || ry != 0.0f || rz != 0.0f);
            this.emissive = emissive;
            this.faces = faces;
        }
    }

    public static void invalidate() {
        cachedCubes = null;
    }

    public static List<BbCube> getCubes(ResourceManager resourceManager) {
        if (cachedCubes != null) return cachedCubes;
        List<BbCube> result = new ArrayList<>();
        try {
            InputStream stream = null;
            if (resourceManager != null) {
                Optional<Resource> res = resourceManager.getResource(MODEL_ID);
                if (res.isPresent()) {
                    stream = res.get().getInputStream();
                }
            }
            if (stream == null) {
                stream = BbModelLoader.class.getResourceAsStream("/assets/noticeboardquests/models/notice_board.bbmodel");
            }
            if (stream == null) {
                NoticeBoardQuestsMod.LOGGER.error("Missing notice_board.bbmodel resource!");
                cachedCubes = result;
                return result;
            }
            try (InputStream is = stream;
                 Reader reader = new InputStreamReader(is, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                if (root.has("resolution")) {
                    JsonObject res = root.getAsJsonObject("resolution");
                    texWidth = res.has("width") ? res.get("width").getAsFloat() : 256.0f;
                    texHeight = res.has("height") ? res.get("height").getAsFloat() : 256.0f;
                }
                if (root.has("elements")) {
                    JsonArray elements = root.getAsJsonArray("elements");
                    for (JsonElement el : elements) {
                        if (!el.isJsonObject()) continue;
                        BbCube cube = parseCube(el.getAsJsonObject());
                        if (cube != null) result.add(cube);
                    }
                }
            }
            NoticeBoardQuestsMod.LOGGER.info("Loaded {} cubes from notice_board.bbmodel ({}x{})", result.size(), (int) texWidth, (int) texHeight);
        } catch (Exception e) {
            NoticeBoardQuestsMod.LOGGER.error("Failed to parse notice_board.bbmodel", e);
        }
        cachedCubes = result;
        return cachedCubes;
    }

    private static BbCube parseCube(JsonObject obj) {
        if (obj.has("visibility") && !obj.get("visibility").getAsBoolean()) return null;
        if (!obj.has("from") || !obj.has("to")) return null;

        String name = obj.has("name") ? obj.get("name").getAsString() : "cube";
        JsonArray from = obj.getAsJsonArray("from");
        JsonArray to = obj.getAsJsonArray("to");
        float fx = from.get(0).getAsFloat();
        float fy = from.get(1).getAsFloat();
        float fz = from.get(2).getAsFloat();
        float tx = to.get(0).getAsFloat();
        float ty = to.get(1).getAsFloat();
        float tz = to.get(2).getAsFloat();

        float ox = (fx + tx) * 0.5f;
        float oy = (fy + ty) * 0.5f;
        float oz = (fz + tz) * 0.5f;
        if (obj.has("origin")) {
            JsonArray orig = obj.getAsJsonArray("origin");
            ox = orig.get(0).getAsFloat();
            oy = orig.get(1).getAsFloat();
            oz = orig.get(2).getAsFloat();
        }

        float rx = 0.0f, ry = 0.0f, rz = 0.0f;
        if (obj.has("rotation")) {
            JsonArray rot = obj.getAsJsonArray("rotation");
            rx = rot.get(0).getAsFloat();
            ry = rot.get(1).getAsFloat();
            rz = rot.get(2).getAsFloat();
        }

        boolean emissive = name.toLowerCase(Locale.ROOT).contains("glow");
        Map<Direction, BbFace> faces = new EnumMap<>(Direction.class);
        if (obj.has("faces")) {
            JsonObject fObj = obj.getAsJsonObject("faces");
            for (Direction dir : Direction.values()) {
                String key = dir.getName();
                if (!fObj.has(key)) continue;
                JsonObject fd = fObj.getAsJsonObject(key);
                if (!fd.has("uv")) continue;
                JsonArray uv = fd.getAsJsonArray("uv");
                float u1 = uv.get(0).getAsFloat() / texWidth;
                float v1 = uv.get(1).getAsFloat() / texHeight;
                float u2 = uv.get(2).getAsFloat() / texWidth;
                float v2 = uv.get(3).getAsFloat() / texHeight;
                faces.put(dir, new BbFace(u1, v1, u2, v2));
            }
        }
        return new BbCube(name, fx, fy, fz, tx, ty, tz, ox, oy, oz, rx, ry, rz, emissive, faces);
    }
}
