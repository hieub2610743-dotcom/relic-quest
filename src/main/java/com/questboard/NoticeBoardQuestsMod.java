package com.questboard;

import com.questboard.block.ModBlocks;
import com.questboard.command.QuestBoardCommand;
import com.questboard.network.QuestNetworking;
import com.questboard.quest.QuestConfig;
import com.questboard.quest.QuestRegistry;
import com.questboard.quest.QuestService;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityCombatEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.resource.ResourceManager;
import net.minecraft.resource.ResourceType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NoticeBoardQuestsMod implements ModInitializer {
    public static final String MOD_ID = "noticeboardquests";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private int biomeCheckTimer = 0;

    @Override
    public void onInitialize() {
        QuestConfig.load();
        QuestRegistry.loadBuiltin();
        ModBlocks.register();
        QuestNetworking.registerServerReceivers();

        ResourceManagerHelper.get(ResourceType.SERVER_DATA).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public Identifier getFabricId() {
                return new Identifier(MOD_ID, "quests_reload");
            }

            @Override
            public void reload(ResourceManager manager) {
                QuestRegistry.loadFromResourceManager(manager);
            }
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                QuestBoardCommand.register(dispatcher));

        ServerEntityCombatEvents.AFTER_KILLED_OTHER_ENTITY.register((world, entity, killedEntity) -> {
            if (entity instanceof ServerPlayerEntity player) {
                QuestService.onEntityKilled(world, player, killedEntity);
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            biomeCheckTimer++;
            if (biomeCheckTimer >= 40) {
                biomeCheckTimer = 0;
                QuestService.checkAllPlayersBiomes(server);
            }
        });

        LOGGER.info("Medieval Notice Board Quests initialized!");
    }
}
