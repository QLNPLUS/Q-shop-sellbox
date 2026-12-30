package com.qshop.sellbox;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SellBoxMod implements ModInitializer {
    public static final String MODID = "qshop_sellbox";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);
    public static final SellBoxBlock SELL_BOX = new SellBoxBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS));
    public static final BlockItem SELL_BOX_ITEM = new BlockItem(SELL_BOX, new Item.Properties());
    public static final BlockEntityType<SellBoxBlockEntity> SELL_BOX_ENTITY =
            BlockEntityType.Builder.of(SellBoxBlockEntity::new, SELL_BOX).build(null);
    public static final MenuType<SellBoxMenu> SELL_BOX_MENU = new ExtendedScreenHandlerType<>(SellBoxMenu::new, BlockPos.STREAM_CODEC);
    public static final MenuType<SellBoxCommandMenu> SELL_BOX_COMMAND_MENU =
            new MenuType<>(SellBoxCommandMenu::new, FeatureFlags.VANILLA_SET);

    public static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(MODID, path); }

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.BLOCK, id("sell_box"), SELL_BOX);
        Registry.register(BuiltInRegistries.ITEM, id("sell_box"), SELL_BOX_ITEM);
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("sell_box"), SELL_BOX_ENTITY);
        Registry.register(BuiltInRegistries.MENU, id("sell_box"), SELL_BOX_MENU);
        Registry.register(BuiltInRegistries.MENU, id("sell_box_command"), SELL_BOX_COMMAND_MENU);
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("sell_box"), FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.qshop_sellbox.sell_box"))
                .icon(() -> new ItemStack(SELL_BOX_ITEM))
                .displayItems((params, entries) -> entries.accept(SELL_BOX_ITEM)).build());
        ItemStorage.SIDED.registerForBlockEntity((box, side) -> box.storage(), SELL_BOX_ENTITY);
        SellBoxNetwork.init();
        SellBoxEvents.init();
    }
}
