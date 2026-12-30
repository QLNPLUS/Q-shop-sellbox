package com.qshop.sellbox;

import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

abstract class NativeBlock extends BaseEntityBlock {
    NativeBlock(BlockBehaviour.Properties properties) { super(properties); }

    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(SellBoxBlock::new);
    }
}
