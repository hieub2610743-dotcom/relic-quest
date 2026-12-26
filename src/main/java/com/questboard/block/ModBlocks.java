package com.questboard.block;

import com.questboard.NoticeBoardQuestsMod;
import net.fabricmc.fabric.api.item.v1.FabricItemSettings;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.object.builder.v1.block.FabricBlockSettings;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.Block;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

public class ModBlocks {
    public static final Block NOTICE_BOARD_BLOCK = Registry.register(
            Registries.BLOCK,
            new Identifier(NoticeBoardQuestsMod.MOD_ID, "notice_board"),
            new NoticeBoardBlock(FabricBlockSettings.create()
                    .strength(2.5f, 3.5f)
                    .sounds(BlockSoundGroup.WOOD)
                    .nonOpaque()
                    .dropsNothing())
    );

    public static final Block NOTICE_BOARD_PART_BLOCK = Registry.register(
            Registries.BLOCK,
            new Identifier(NoticeBoardQuestsMod.MOD_ID, "notice_board_part"),
            new NoticeBoardPartBlock(FabricBlockSettings.create()
                    .strength(2.5f, 3.5f)
                    .sounds(BlockSoundGroup.WOOD)
                    .nonOpaque()
                    .dropsNothing()
                    .luminance(state -> (state.get(NoticeBoardPartBlock.OFFSET_Y) == 1 && state.get(NoticeBoardPartBlock.OFFSET_X) != 1) ? 12 : 0))
    );

    public static final Item NOTICE_BOARD_ITEM = Registry.register(
            Registries.ITEM,
            new Identifier(NoticeBoardQuestsMod.MOD_ID, "notice_board"),
            new BlockItem(NOTICE_BOARD_BLOCK, new FabricItemSettings().maxCount(16))
    );

    public static final BlockEntityType<NoticeBoardBlockEntity> NOTICE_BOARD_BE = Registry.register(
            Registries.BLOCK_ENTITY_TYPE,
            new Identifier(NoticeBoardQuestsMod.MOD_ID, "notice_board"),
            FabricBlockEntityTypeBuilder.create(NoticeBoardBlockEntity::new, NOTICE_BOARD_BLOCK).build()
    );

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FUNCTIONAL).register(entries ->
                entries.add(NOTICE_BOARD_ITEM));
    }
}
