package com.qshop.sellbox;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ContainerStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
    public static final SellBoxBlock SELL_BOX = new SellBoxBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)
            .setId(ResourceKey.create(Registries.BLOCK, id("sell_box"))));
    public static final BlockItem SELL_BOX_ITEM = new BlockItem(SELL_BOX, new Item.Properties()
            .setId(ResourceKey.create(Registries.ITEM, id("sell_box"))).useBlockDescriptionPrefix());
    public static final BlockEntityType<SellBoxBlockEntity> SELL_BOX_ENTITY =
            FabricBlockEntityTypeBuilder.create(SellBoxBlockEntity::new, SELL_BOX).build();
    public static final MenuType<SellBoxMenu> SELL_BOX_MENU = new ExtendedMenuType<>(SellBoxMenu::new, BlockPos.STREAM_CODEC);
    public static final MenuType<SellBoxCommandMenu> SELL_BOX_COMMAND_MENU =
            new MenuType<>(SellBoxCommandMenu::new, FeatureFlags.VANILLA_SET);

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath(MODID, path); }

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.BLOCK, id("sell_box"), SELL_BOX);
        Registry.register(BuiltInRegistries.ITEM, id("sell_box"), SELL_BOX_ITEM);
        Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id("sell_box"), SELL_BOX_ENTITY);
        Registry.register(BuiltInRegistries.MENU, id("sell_box"), SELL_BOX_MENU);
        Registry.register(BuiltInRegistries.MENU, id("sell_box_command"), SELL_BOX_COMMAND_MENU);
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("sell_box"), FabricCreativeModeTab.builder()
                .title(Component.translatable("itemGroup.qshop_sellbox"))
                .icon(() -> new ItemStack(SELL_BOX_ITEM))
                .displayItems((params, entries) -> entries.accept(SELL_BOX_ITEM)).build());
        ItemStorage.SIDED.registerForBlockEntity((box, side) -> ContainerStorage.of(box.items(), null), SELL_BOX_ENTITY);
        SellBoxTransport.init();
        SellBoxEvents.init();
    }

    static SellBoxBlock block() { return SELL_BOX; }
    static BlockEntityType<SellBoxBlockEntity> boxEntity() { return SELL_BOX_ENTITY; }
    static MenuType<SellBoxMenu> boxMenu() { return SELL_BOX_MENU; }
    static MenuType<SellBoxCommandMenu> commandMenu() { return SELL_BOX_COMMAND_MENU; }
    static net.minecraft.sounds.SoundEvent successSound() { return com.qshop.QShopMod.TRADE_SUCCESS_SOUND; }
    static void postCurrency(com.qshop.api.CurrencyChangedEvent event) {
        com.qshop.api.CurrencyChangedEvent.EVENT.invoker().onCurrencyChanged(event);
    }
}
