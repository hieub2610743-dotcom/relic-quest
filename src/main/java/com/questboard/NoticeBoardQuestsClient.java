package com.questboard;

import com.questboard.block.ModBlocks;
import com.questboard.client.BbModelLoader;
import com.questboard.client.NoticeBoardRenderer;
import com.questboard.client.QuestBoardScreen;
import com.questboard.client.QuestDetailScreen;
import com.questboard.network.BoardViewData;
import com.questboard.network.QuestNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.util.Identifier;

@Environment(EnvType.CLIENT)
public class NoticeBoardQuestsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BlockEntityRendererRegistry.register(ModBlocks.NOTICE_BOARD_BE, NoticeBoardRenderer::new);

        ResourceManagerHelper.get(ResourceType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return new Identifier(NoticeBoardQuestsMod.MOD_ID, "bbmodel_reload");
            }

            @Override
            public void reload(ResourceManager manager) {
                BbModelLoader.invalidate();
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(QuestNetworking.OPEN_BOARD_S2C, (client, handler, buf, responseSender) -> {
            BoardViewData data = BoardViewData.read(buf);
            client.execute(() -> {
                if (data.initialSlot >= 0 && data.initialSlot < data.slots.size()) {
                    client.setScreen(new QuestDetailScreen(data, data.initialSlot));
                } else {
                    client.setScreen(new QuestBoardScreen(data));
                }
            });
        });
    }
}
