package com.questboard.client;

import com.questboard.NoticeBoardQuestsMod;
import com.questboard.block.NoticeBoardBlock;
import com.questboard.block.NoticeBoardBlockEntity;
import com.questboard.quest.QuestInstance;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

import java.util.List;

public class NoticeBoardRenderer implements BlockEntityRenderer<NoticeBoardBlockEntity> {
    private static final Identifier BOARD_TEXTURE = new Identifier(NoticeBoardQuestsMod.MOD_ID, "textures/block/notice_board.png");
    private static final Identifier WHITE_TEXTURE = new Identifier(NoticeBoardQuestsMod.MOD_ID, "textures/gui/white.png");

    // 3 poster centers on main_board north (-Z) face in Blockbench units
    private static final float[] SLOT_CX = { 7.98f, 0.0f, -7.98f };
    private static final float SLOT_CY = 21.35f;
    private static final float[] SLOT_CZ = { -1.03f, -1.045f, -1.06f };
    private static final float POSTER_W = 7.28f;
    private static final float POSTER_H = 11.20f;

    public NoticeBoardRenderer(BlockEntityRendererFactory.Context context) {
    }

    @Override
    public boolean rendersOutsideBoundingBox(NoticeBoardBlockEntity blockEntity) {
        return true;
    }

    @Override
    public int getRenderDistance() {
        return 96;
    }

    @Override
    public void render(NoticeBoardBlockEntity entity, float tickDelta, MatrixStack matrices,
                       VertexConsumerProvider vertexConsumers, int light, int overlay) {
        Direction facing = entity.getCachedState().get(NoticeBoardBlock.FACING);
        float yawDeg = 180.0f - facing.asRotation();

        List<BbModelLoader.BbCube> cubes = BbModelLoader.getCubes(MinecraftClient.getInstance().getResourceManager());

        matrices.push();
        matrices.translate(0.5, 0.0, 0.5);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yawDeg));

        VertexConsumer boardVc = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(BOARD_TEXTURE));
        for (BbModelLoader.BbCube cube : cubes) {
            renderCube(cube, matrices, boardVc, light, OverlayTexture.DEFAULT_UV);
        }

        // Render active quest posters (1..3 sheets)
        List<QuestInstance> quests = entity.getQuests();
        int count = Math.min(3, quests.size());
        for (int i = 0; i < count; i++) {
            QuestInstance inst = quests.get(i);
            renderPoster(inst, i, matrices, vertexConsumers, light);
        }

        matrices.pop();
    }

    private void renderCube(BbModelLoader.BbCube cube, MatrixStack matrices, VertexConsumer vc, int light, int overlay) {
        matrices.push();
        if (cube.hasRotation) {
            matrices.translate(cube.ox / 16.0f, cube.oy / 16.0f, cube.oz / 16.0f);
            if (cube.rz != 0.0f) matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(cube.rz));
            if (cube.ry != 0.0f) matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(cube.ry));
            if (cube.rx != 0.0f) matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(cube.rx));
            matrices.translate(-cube.ox / 16.0f, -cube.oy / 16.0f, -cube.oz / 16.0f);
        }

        float fx = cube.fx / 16.0f;
        float fy = cube.fy / 16.0f;
        float fz = cube.fz / 16.0f;
        float tx = cube.tx / 16.0f;
        float ty = cube.ty / 16.0f;
        float tz = cube.tz / 16.0f;

        int useLight = cube.emissive ? LightmapTextureManager.MAX_LIGHT_COORDINATE : light;
        Matrix4f posMat = matrices.peek().getPositionMatrix();
        Matrix3f normMat = matrices.peek().getNormalMatrix();

        // North (-Z): viewer looking +Z -> left is +X, right is -X
        BbModelLoader.BbFace north = cube.faces.get(Direction.NORTH);
        if (north != null) {
            quad(vc, posMat, normMat,
                    tx, ty, fz, north.u1, north.v1,
                    fx, ty, fz, north.u2, north.v1,
                    fx, fy, fz, north.u2, north.v2,
                    tx, fy, fz, north.u1, north.v2,
                    0, 0, -1, useLight, overlay, 255, 255, 255, 255);
        }

        // South (+Z): viewer looking -Z -> left is -X, right is +X
        BbModelLoader.BbFace south = cube.faces.get(Direction.SOUTH);
        if (south != null) {
            quad(vc, posMat, normMat,
                    fx, ty, tz, south.u1, south.v1,
                    tx, ty, tz, south.u2, south.v1,
                    tx, fy, tz, south.u2, south.v2,
                    fx, fy, tz, south.u1, south.v2,
                    0, 0, 1, useLight, overlay, 255, 255, 255, 255);
        }

        // East (+X): viewer looking -X -> left is +Z, right is -Z
        BbModelLoader.BbFace east = cube.faces.get(Direction.EAST);
        if (east != null) {
            quad(vc, posMat, normMat,
                    tx, ty, tz, east.u1, east.v1,
                    tx, ty, fz, east.u2, east.v1,
                    tx, fy, fz, east.u2, east.v2,
                    tx, fy, tz, east.u1, east.v2,
                    1, 0, 0, useLight, overlay, 255, 255, 255, 255);
        }

        // West (-X): viewer looking +X -> left is -Z, right is +Z
        BbModelLoader.BbFace west = cube.faces.get(Direction.WEST);
        if (west != null) {
            quad(vc, posMat, normMat,
                    fx, ty, fz, west.u1, west.v1,
                    fx, ty, tz, west.u2, west.v1,
                    fx, fy, tz, west.u2, west.v2,
                    fx, fy, fz, west.u1, west.v2,
                    -1, 0, 0, useLight, overlay, 255, 255, 255, 255);
        }

        // Up (+Y)
        BbModelLoader.BbFace up = cube.faces.get(Direction.UP);
        if (up != null) {
            quad(vc, posMat, normMat,
                    fx, ty, fz, up.u1, up.v1,
                    fx, ty, tz, up.u1, up.v2,
                    tx, ty, tz, up.u2, up.v2,
                    tx, ty, fz, up.u2, up.v1,
                    0, 1, 0, useLight, overlay, 255, 255, 255, 255);
        }

        // Down (-Y)
        BbModelLoader.BbFace down = cube.faces.get(Direction.DOWN);
        if (down != null) {
            quad(vc, posMat, normMat,
                    fx, fy, tz, down.u1, down.v1,
                    fx, fy, fz, down.u1, down.v2,
                    tx, fy, fz, down.u2, down.v2,
                    tx, fy, tz, down.u2, down.v1,
                    0, -1, 0, useLight, overlay, 255, 255, 255, 255);
        }

        matrices.pop();
    }

    private void renderPoster(QuestInstance inst, int slotIndex, MatrixStack matrices,
                              VertexConsumerProvider vertexConsumers, int light) {
        float cx = SLOT_CX[slotIndex] / 16.0f;
        float cy = SLOT_CY / 16.0f;
        float cz = SLOT_CZ[slotIndex] / 16.0f;
        float hw = (POSTER_W * 0.5f) / 16.0f;
        float hh = (POSTER_H * 0.5f) / 16.0f;

        matrices.push();
        matrices.translate(cx, cy, cz);
        if (inst.tiltDegrees != 0.0f) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(inst.tiltDegrees));
        }

        Matrix4f posMat = matrices.peek().getPositionMatrix();
        Matrix3f normMat = matrices.peek().getNormalMatrix();

        VertexConsumer paperVc = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(inst.category.getTextureId()));
        quad(paperVc, posMat, normMat,
                hw, hh, 0.0f, 0.0f, 0.0f,
                -hw, hh, 0.0f, 1.0f, 0.0f,
                -hw, -hh, 0.0f, 1.0f, 1.0f,
                hw, -hh, 0.0f, 0.0f, 1.0f,
                0, 0, -1, light, OverlayTexture.DEFAULT_UV, 255, 255, 255, 255);

        // Subtle rank colored strip tab at top-right corner of the pinned poster (viewer right = -X)
        int col = inst.rank.getBadgeColor();
        int r = (col >> 16) & 0xFF;
        int g = (col >> 8) & 0xFF;
        int b = col & 0xFF;
        float bx1 = -hw + 0.025f;
        float bx2 = -hw + 0.115f;
        float by1 = hh - 0.135f;
        float by2 = hh - 0.045f;
        VertexConsumer badgeVc = vertexConsumers.getBuffer(RenderLayer.getEntityCutoutNoCull(WHITE_TEXTURE));
        quad(badgeVc, posMat, normMat,
                bx2, by2, -0.004f, 0, 0,
                bx1, by2, -0.004f, 1, 0,
                bx1, by1, -0.004f, 1, 1,
                bx2, by1, -0.004f, 0, 1,
                0, 0, -1, light, OverlayTexture.DEFAULT_UV, r, g, b, 255);

        matrices.pop();
    }

    private static void quad(VertexConsumer vc, Matrix4f posMat, Matrix3f normMat,
                             float x1, float y1, float z1, float u1, float v1,
                             float x2, float y2, float z2, float u2, float v2,
                             float x3, float y3, float z3, float u3, float v3,
                             float x4, float y4, float z4, float u4, float v4,
                             float nx, float ny, float nz, int light, int overlay,
                             int r, int g, int b, int a) {
        vc.vertex(posMat, x1, y1, z1).color(r, g, b, a).texture(u1, v1).overlay(overlay).light(light).normal(normMat, nx, ny, nz).next();
        vc.vertex(posMat, x2, y2, z2).color(r, g, b, a).texture(u2, v2).overlay(overlay).light(light).normal(normMat, nx, ny, nz).next();
        vc.vertex(posMat, x3, y3, z3).color(r, g, b, a).texture(u3, v3).overlay(overlay).light(light).normal(normMat, nx, ny, nz).next();
        vc.vertex(posMat, x4, y4, z4).color(r, g, b, a).texture(u4, v4).overlay(overlay).light(light).normal(normMat, nx, ny, nz).next();
    }
}
